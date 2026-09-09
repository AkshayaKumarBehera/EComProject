package com.fashion.commerce.occ.web;

import com.fashion.commerce.occ.OccCartResolver;
import com.fashion.commerce.sales.api.CartDirectory;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import com.fashion.commerce.user.api.AccountService;
import com.fashion.commerce.user.api.AddressCommand;
import com.fashion.commerce.user.api.AddressLookup;
import com.fashion.commerce.user.api.AddressView;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * The delivery address on a cart.
 *
 * <p>Distinct from the address book next door in one way that shapes everything
 * here: a cart may have no customer behind it. A guest fills a cart, ships it
 * somewhere, and only becomes a person at checkout — so these endpoints accept
 * an {@code anonymous} user and a {@code client_credentials} token, and lean on
 * {@link OccCartResolver} rather than the address book's stricter rule.
 *
 * <p>The consequence is two kinds of address. A signed-in customer's delivery
 * address is an entry in their book, and stays theirs. A guest's is
 * <em>detached</em> — owned by nobody, reachable only through the cart holding
 * it, and deleted when the cart lets it go.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/users/{userId}/carts/{cartId}/addresses/delivery")
class OccCartAddressController {

    private final CartService carts;
    private final OccCartResolver resolver;
    private final AccountService accounts;
    private final AddressLookup addresses;
    private final OccAddressMapper mapper;
    private final StoreDirectory stores;

    OccCartAddressController(CartService carts,
                             OccCartResolver resolver, AccountService accounts,
                             AddressLookup addresses, OccAddressMapper mapper,
                             StoreDirectory stores) {
        this.carts = carts;
        this.resolver = resolver;
        this.accounts = accounts;
        this.addresses = addresses;
        this.mapper = mapper;
        this.stores = stores;
    }

    // ----------------------------------------------------------------- 3.4.1

    /** Creates an address and assigns it to the cart as the delivery address. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OccDtos.Address create(@PathVariable String baseSiteId, @PathVariable String userId,
                           @PathVariable String cartId,
                           @RequestBody OccDtos.Address body,
                           @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartDirectory.CartRef cart = resolver.resolve(userId, cartId, requireSite(baseSiteId));
        AddressCommand command = mapper.command(body, null);

        AddressView saved = cart.isAnonymous()
            // Nobody to own it. It lives and dies with this cart.
            ? addresses.createDetached(command)
            // A signed-in customer gets it in their book, which is what OOTB
            // does and what a shopper expects: an address typed at checkout is
            // there the next time they check out.
            : accounts.addAddress(cart.customerId(), command);

        replaceDeliveryAddress(cart, saved.id());
        return mapper.view(saved);
    }

    // ----------------------------------------------------------------- 3.4.2

    /**
     * Assigns an address that already exists.
     *
     * <p>The address has to be one the caller could legitimately name, which for
     * a guest means the one already on this cart — an anonymous caller has no
     * address book to choose from, so any other id is one they guessed.
     */
    @PutMapping
    @ResponseStatus(HttpStatus.OK)
    void set(@PathVariable String baseSiteId, @PathVariable String userId,
             @PathVariable String cartId, @RequestParam String addressId) {
        UUID storeId = requireSite(baseSiteId);
        CartDirectory.CartRef cart = resolver.resolve(userId, cartId, storeId);
        UUID requested = uuid(addressId);

        AddressView address = cart.isAnonymous()
            ? guestAddress(cart, requested)
            : ownedAddress(cart.customerId(), requested);

        requireDeliverable(storeId, address);
        replaceDeliveryAddress(cart, address.id());
    }

    // ----------------------------------------------------------------- 3.4.3

    /** Removes the delivery address from the cart. */
    @DeleteMapping
    @ResponseStatus(HttpStatus.OK)
    void remove(@PathVariable String baseSiteId, @PathVariable String userId,
                @PathVariable String cartId) {
        CartDirectory.CartRef cart = resolver.resolve(userId, cartId, requireSite(baseSiteId));

        carts.clearDeliveryAddress(cart.id());
        // A detached address exists only to serve this cart, so unlinking it is
        // the end of its life. An address-book entry is left alone — it is the
        // customer's, and they only changed their mind about this order.
        if (cart.deliveryAddressId() != null) {
            addresses.deleteIfDetached(cart.deliveryAddressId());
        }
    }

    // ---------------------------------------------------------------- detail

    /**
     * Points the cart at a new address and cleans up the one it replaced.
     *
     * <p>Without the second half, every corrected address at guest checkout
     * leaves a detached row behind holding somebody's name, phone and street.
     */
    private void replaceDeliveryAddress(CartDirectory.CartRef cart, UUID addressId) {
        UUID previous = cart.deliveryAddressId();
        carts.setDeliveryAddress(cart.id(), addressId);
        if (previous != null && !previous.equals(addressId)) {
            addresses.deleteIfDetached(previous);
        }
    }

    /** A guest may only re-assign the address already on their own cart. */
    private AddressView guestAddress(CartDirectory.CartRef cart, UUID addressId) {
        if (!addressId.equals(cart.deliveryAddressId())) {
            throw BusinessException.notFound("Address", addressId);
        }
        return addresses.byId(addressId)
            .orElseThrow(() -> BusinessException.notFound("Address", addressId));
    }

    /** Another customer's address id behaves exactly like one that does not exist. */
    private AddressView ownedAddress(UUID customerId, UUID addressId) {
        return accounts.addresses(customerId).stream()
            .filter(a -> a.id().equals(addressId)).findFirst()
            .orElseThrow(() -> BusinessException.notFound("Address", addressId));
    }

    /**
     * The base store's delivery countries, which here is the one country it
     * trades in. A cart that ships somewhere the store does not deliver would
     * fail at fulfilment, long after the customer has paid.
     */
    private void requireDeliverable(UUID storeId, AddressView address) {
        String storeCountry = stores.profile(storeId)
            .map(StoreDirectory.StoreProfile::country).orElse(OccAddressMapper.COUNTRY);
        if (address.country() != null && !address.country().equalsIgnoreCase(storeCountry)) {
            throw BusinessException.badRequest("cart.address_not_deliverable",
                "This store does not deliver to " + address.country());
        }
    }

    private UUID requireSite(String baseSiteId) {
        return stores.idForCode(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));
    }

    private static UUID uuid(String addressId) {
        try {
            return UUID.fromString(addressId);
        } catch (IllegalArgumentException e) {
            throw BusinessException.notFound("Address", addressId);
        }
    }
}
