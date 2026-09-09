package com.fashion.commerce.occ.web;

import com.fashion.commerce.occ.IndianRegions;
import com.fashion.commerce.occ.OccUserResolver;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import com.fashion.commerce.user.api.AccountService;
import com.fashion.commerce.user.api.AddressView;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * A customer's address book, on the OCC surface.
 *
 * <p>The first OCC endpoints here that touch personal data. Everything before
 * them was catalogue reads a machine token could legitimately make; these need a
 * token that identifies a person, and {@link OccUserResolver} is where that is
 * enforced.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/users/{userId}/addresses")
class OccAddressController {

    private final AccountService accounts;
    private final OccUserResolver users;
    private final StoreDirectory stores;
    private final OccAddressMapper mapper;

    OccAddressController(AccountService accounts, OccUserResolver users,
                         StoreDirectory stores, OccAddressMapper mapper) {
        this.accounts = accounts;
        this.users = users;
        this.stores = stores;
        this.mapper = mapper;
    }

    // ----------------------------------------------------------------- 3.1.2

    @GetMapping
    OccDtos.AddressList list(@PathVariable String baseSiteId, @PathVariable String userId,
                             @RequestParam(defaultValue = "DEFAULT") String fields) {
        requireSite(baseSiteId);
        return new OccDtos.AddressList(accounts.addresses(users.resolve(userId)).stream()
            .map(this::view).toList());
    }

    // ----------------------------------------------------------------- 3.1.1

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OccDtos.Address create(@PathVariable String baseSiteId, @PathVariable String userId,
                           @RequestBody OccDtos.Address address,
                           @RequestParam(defaultValue = "DEFAULT") String fields) {
        requireSite(baseSiteId);
        UUID customerId = users.resolve(userId);

        AddressView created = accounts.addAddress(customerId, mapper.command(address, null));
        if (Boolean.TRUE.equals(address.defaultAddress())) {
            accounts.setDefaultShipping(customerId, created.id());
            created = reload(customerId, created.id());
        }
        return view(created);
    }

    // ----------------------------------------------------------------- 3.1.4

    @GetMapping("/{addressId}")
    OccDtos.Address one(@PathVariable String baseSiteId, @PathVariable String userId,
                        @PathVariable String addressId,
                        @RequestParam(defaultValue = "DEFAULT") String fields) {
        requireSite(baseSiteId);
        return view(reload(users.resolve(userId), uuid(addressId)));
    }

    // ----------------------------------------------------------------- 3.1.5

    /**
     * Full replacement, as the contract states: anything absent is reset.
     *
     * <p>That is genuinely destructive — a client that omits {@code line2}
     * clears it — but it is what PUT means here and what an OOTB client expects.
     * The alternative is PATCH below, which is why both exist.
     */
    @PutMapping("/{addressId}")
    ResponseEntity<Void> replace(@PathVariable String baseSiteId, @PathVariable String userId,
                                 @PathVariable String addressId,
                                 @RequestBody OccDtos.Address address) {
        requireSite(baseSiteId);
        UUID customerId = users.resolve(userId);
        UUID id = uuid(addressId);
        reload(customerId, id);                       // 404 before we change anything

        accounts.updateAddress(customerId, id, mapper.command(address, null));
        applyDefault(customerId, id, address.defaultAddress());
        return ResponseEntity.ok().build();
    }

    // ----------------------------------------------------------------- 3.1.7

    /**
     * Partial update: only what was sent changes.
     *
     * <p>The existing address is read first and used as the base, so an omitted
     * field keeps its value rather than being reset. That difference from PUT is
     * the entire reason a client would choose this verb.
     */
    @PatchMapping("/{addressId}")
    ResponseEntity<Void> patch(@PathVariable String baseSiteId, @PathVariable String userId,
                               @PathVariable String addressId,
                               @RequestBody OccDtos.Address changes) {
        requireSite(baseSiteId);
        UUID customerId = users.resolve(userId);
        UUID id = uuid(addressId);
        AddressView existing = reload(customerId, id);

        accounts.updateAddress(customerId, id, mapper.command(changes, existing));
        applyDefault(customerId, id, changes.defaultAddress());
        return ResponseEntity.ok().build();
    }

    // ----------------------------------------------------------------- 3.1.6

    @DeleteMapping("/{addressId}")
    ResponseEntity<Void> delete(@PathVariable String baseSiteId, @PathVariable String userId,
                                @PathVariable String addressId) {
        requireSite(baseSiteId);
        accounts.deleteAddress(users.resolve(userId), uuid(addressId));
        return ResponseEntity.ok().build();
    }

    // ----------------------------------------------------------------- 3.1.3

    /**
     * Checks an address without saving it.
     *
     * <p>Deliberately not a geocoder. There is no PIN-code database behind this,
     * so it validates what can be checked with certainty — the fields delivery
     * needs, and that the PIN is a real Indian format — and says so rather than
     * implying a lookup that did not happen. Claiming an address is deliverable
     * on the strength of a regex would be worse than checking nothing.
     */
    @PostMapping("/verification")
    OccDtos.AddressValidation verify(@PathVariable String baseSiteId,
                                     @PathVariable String userId,
                                     @RequestBody OccDtos.Address address,
                                     @RequestParam(defaultValue = "DEFAULT") String fields) {
        requireSite(baseSiteId);
        users.resolve(userId);

        List<OccDtos.Error> errors = new ArrayList<>();
        require(errors, "firstName", OccAddressMapper.name(address));
        require(errors, "line1", address.line1());
        require(errors, "town", address.town());
        require(errors, "postalCode", address.postalCode());
        // Either form counts as having supplied a state, since a client that
        // uses the region dropdown sends only the code.
        OccDtos.Region region = address.region();
        String regionName = region == null ? null : region.name();
        String regionCode = region == null ? null : region.isocode();
        if (blank(regionName) && blank(regionCode)) {
            require(errors, "region", null);
        } else if (blank(regionName) && !IndianRegions.isKnownCode(regionCode)) {
            errors.add(error("region", "invalid",
                "Not an Indian state or union territory: " + regionCode));
        }

        String phone = OccAddressMapper.phone(address);
        if (phone == null || phone.isBlank()) {
            require(errors, "phone", null);
        } else if (!phone.replaceAll("[^0-9]", "").matches("^(91)?[6-9][0-9]{9}$")) {
            // A courier cannot deliver without reaching someone, so a number
            // that cannot be dialled is a rejection rather than a warning.
            errors.add(error("phone", "invalid",
                "Enter a 10-digit Indian mobile number"));
        }

        String postcode = address.postalCode() == null ? "" : address.postalCode().trim();
        if (!postcode.isEmpty() && !postcode.matches("^[1-9][0-9]{5}$")) {
            errors.add(error("postalCode", "invalid",
                "An Indian PIN code is six digits and does not start with zero"));
        }

        return new OccDtos.AddressValidation(new OccDtos.ErrorList(errors),
            errors.isEmpty() ? "ACCEPT" : "REJECT",
            // No suggestions: inventing a corrected address without a reference
            // dataset would be a guess a customer might accept as authoritative.
            List.of());
    }

    // ----------------------------------------------------------------- detail

    /**
     * Builds the command, optionally on top of an existing address.
     *
     * @param base when non-null, absent fields keep their current value — the
     *             difference between PATCH and PUT
     */
    private void applyDefault(UUID customerId, UUID addressId, Boolean isDefault) {
        if (Boolean.TRUE.equals(isDefault)) accounts.setDefaultShipping(customerId, addressId);
    }

    private OccDtos.Address view(AddressView a) {
        return mapper.view(a);
    }

    private void require(List<OccDtos.Error> errors, String field, String value) {
        if (value == null || value.isBlank()) {
            errors.add(error(field, "missing", "This field is required"));
        }
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private OccDtos.Error error(String field, String reason, String message) {
        return new OccDtos.Error("ValidationError", reason, message, "address", field,
            "address." + field + "." + reason);
    }

    private AddressView reload(UUID customerId, UUID addressId) {
        return accounts.addresses(customerId).stream()
            .filter(a -> a.id().equals(addressId)).findFirst()
            // Another customer's address id behaves exactly like one that does
            // not exist. Anything else confirms which ids are real.
            .orElseThrow(() -> BusinessException.notFound("Address", addressId));
    }

    private static UUID uuid(String addressId) {
        try {
            return UUID.fromString(addressId);
        } catch (IllegalArgumentException e) {
            throw BusinessException.notFound("Address", addressId);
        }
    }

    private void requireSite(String baseSiteId) {
        stores.idForCode(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));
    }
}
