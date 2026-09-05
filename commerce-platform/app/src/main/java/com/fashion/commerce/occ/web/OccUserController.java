package com.fashion.commerce.occ.web;

import com.fashion.commerce.occ.OccUserResolver;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import com.fashion.commerce.user.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Customer profiles. Sections 3.29.1–3.29.8.
 *
 * <p>Everything except registration operates on the caller's own account, so
 * {@link OccUserResolver} guards all of it: these endpoints read and rewrite the
 * one record that identifies a person, and an id that merely parses is not
 * permission to touch it.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/users")
class OccUserController {

    private final RegistrationService registration;
    private final AccountService accounts;
    private final PasswordService passwords;
    private final OccUserResolver users;
    private final OccAddressMapper addressMapper;
    private final StoreDirectory stores;

    OccUserController(RegistrationService registration, AccountService accounts,
                      PasswordService passwords, OccUserResolver users,
                      OccAddressMapper addressMapper, StoreDirectory stores) {
        this.registration = registration;
        this.accounts = accounts;
        this.passwords = passwords;
        this.users = users;
        this.addressMapper = addressMapper;
        this.stores = stores;
    }

    // ---------------------------------------------------------------- 3.29.1

    /**
     * Registers a customer.
     *
     * <p>The one endpoint here a machine token may call, because the caller does
     * not have an account yet — that is the point of it.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OccDtos.User register(@PathVariable String baseSiteId,
                          @RequestBody OccDtos.UserSignUp signUp,
                          @RequestParam(defaultValue = "DEFAULT") String fields) {
        StoreDirectory.StoreRef site = site(baseSiteId);
        String login = signUp.uid() != null && !signUp.uid().isBlank()
            ? signUp.uid() : signUp.login();

        AuthTokens issued = registration.registerWithPassword(login, signUp.password(),
            signUp.firstName(), signUp.lastName(), site.id());
        return view(accounts.profile(issued.customerId()), site);
    }

    // ---------------------------------------------------------------- 3.29.2

    @GetMapping("/{userId}")
    OccDtos.User profile(@PathVariable String baseSiteId, @PathVariable String userId,
                         @RequestParam(defaultValue = "DEFAULT") String fields) {
        StoreDirectory.StoreRef site = site(baseSiteId);
        return view(accounts.profile(users.resolve(userId)), site);
    }

    // ---------------------------------------------------------------- 3.29.3

    /**
     * Full replacement, per the contract: what is absent is reset.
     *
     * <p>Genuinely destructive — omitting {@code lastName} clears it — and that
     * is the difference from PATCH below. The login address is the exception: it
     * is not touched here, because changing it needs the password, and 3.29.7
     * exists to do exactly that.
     */
    @PutMapping("/{userId}")
    @ResponseStatus(HttpStatus.OK)
    void replace(@PathVariable String baseSiteId, @PathVariable String userId,
                 @RequestBody OccDtos.User user) {
        site(baseSiteId);
        UUID customerId = users.resolve(userId);
        accounts.updateProfile(customerId, user.firstName(), user.lastName(),
            null, language(user));
    }

    // ---------------------------------------------------------------- 3.29.5

    /** Partial update: an omitted field keeps its value. */
    @PatchMapping("/{userId}")
    @ResponseStatus(HttpStatus.OK)
    void patch(@PathVariable String baseSiteId, @PathVariable String userId,
               @RequestBody OccDtos.User changes) {
        site(baseSiteId);
        UUID customerId = users.resolve(userId);
        CustomerProfile existing = accounts.profile(customerId);

        accounts.updateProfile(customerId,
            coalesce(changes.firstName(), existing.firstName()),
            coalesce(changes.lastName(), existing.lastName()),
            null,
            coalesce(language(changes), existing.preferredLocale()));
    }

    // ---------------------------------------------------------------- 3.29.4

    /**
     * Closes the account.
     *
     * <p>Not a row delete. The customer's orders are tax records — GST invoices
     * must be retained for 72 months under section 36 of the CGST Act — and
     * {@code customer_order.customer_id} has no ON DELETE clause, so the delete
     * would fail anyway for anyone who has ever ordered. The account is closed,
     * its personal data stripped, its addresses removed and every session ended.
     */
    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.OK)
    void close(@PathVariable String baseSiteId, @PathVariable String userId) {
        site(baseSiteId);
        accounts.closeAccount(users.resolve(userId));
    }

    // ---------------------------------------------------------------- 3.29.6

    @GetMapping("/{userId}/customergroups")
    OccDtos.UserGroupList groups(@PathVariable String baseSiteId, @PathVariable String userId,
                                 @RequestParam(defaultValue = "DEFAULT") String fields) {
        site(baseSiteId);
        List<AccountService.CustomerGroup> groups = accounts.groups(users.resolve(userId));
        return new OccDtos.UserGroupList(groups.stream()
            .map(g -> new OccDtos.UserGroup(g.code(), g.name())).toList());
    }

    // ---------------------------------------------------------------- 3.29.7

    @PutMapping("/{userId}/login")
    @ResponseStatus(HttpStatus.OK)
    void changeLogin(@PathVariable String baseSiteId, @PathVariable String userId,
                     @RequestParam String newLogin, @RequestParam String password) {
        site(baseSiteId);
        accounts.changeLogin(users.resolve(userId), newLogin, password);
    }

    // ---------------------------------------------------------------- 3.29.8

    /**
     * Changes the password.
     *
     * <p>{@code old} is documented as optional — required only for a customer —
     * and every caller on this surface is a customer, so it is required here.
     * Treating it as genuinely optional would let an unattended session change
     * the password without knowing it, which is account takeover.
     */
    @PutMapping("/{userId}/password")
    @ResponseStatus(HttpStatus.CREATED)
    void changePassword(@PathVariable String baseSiteId, @PathVariable String userId,
                        @RequestParam("new") String newPassword,
                        @RequestParam(value = "old", required = false) String oldPassword) {
        site(baseSiteId);
        UUID customerId = users.resolve(userId);
        if (oldPassword == null || oldPassword.isBlank()) {
            throw BusinessException.badRequest("password.old_required",
                "Your current password is required");
        }
        passwords.changePassword(customerId, oldPassword, newPassword);
    }

    // ---------------------------------------------------------------- detail

    private OccDtos.User view(CustomerProfile profile, StoreDirectory.StoreRef site) {
        String locale = profile.preferredLocale() == null
            ? site.defaultLocale() : profile.preferredLocale();

        return new OccDtos.User(profile.email(), profile.email(), fullName(profile),
            profile.firstName(), profile.lastName(), null, null,
            new OccDtos.Currency(site.defaultCurrency(), null, null, Boolean.TRUE),
            new OccDtos.Language(locale, locale, null, Boolean.TRUE),
            defaultAddress(profile.id()),
            // The one identifier that survives a change of email address.
            profile.id().toString());
    }

    private OccDtos.Address defaultAddress(UUID customerId) {
        return accounts.addresses(customerId).stream()
            .filter(AddressView::defaultShipping).findFirst()
            .map(addressMapper::view).orElse(null);
    }

    private static String fullName(CustomerProfile profile) {
        String joined = java.util.stream.Stream.of(profile.firstName(), profile.lastName())
            .filter(java.util.Objects::nonNull).filter(p -> !p.isBlank())
            .collect(java.util.stream.Collectors.joining(" "));
        return joined.isBlank() ? null : joined;
    }

    private static String language(OccDtos.User user) {
        return user.language() == null ? null : user.language().isocode();
    }

    private static String coalesce(String preferred, String fallback) {
        return preferred != null && !preferred.isBlank() ? preferred : fallback;
    }

    private StoreDirectory.StoreRef site(String baseSiteId) {
        return stores.resolve(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));
    }
}
