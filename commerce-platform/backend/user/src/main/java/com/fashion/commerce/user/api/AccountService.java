package com.fashion.commerce.user.api;

import java.util.List;
import java.util.UUID;

/** Profile and address book. Every method is scoped to one customer by construction. */
public interface AccountService {

    CustomerProfile profile(UUID customerId);

    CustomerProfile updateProfile(UUID customerId, String firstName, String lastName,
                                  String email, String preferredLocale);

    List<AddressView> addresses(UUID customerId);

    AddressView addAddress(UUID customerId, AddressCommand command);

    AddressView updateAddress(UUID customerId, UUID addressId, AddressCommand command);

    void deleteAddress(UUID customerId, UUID addressId);

    void setDefaultShipping(UUID customerId, UUID addressId);

    void setDefaultBilling(UUID customerId, UUID addressId);

    /**
     * Changes the address a customer signs in with, on proof of their password.
     *
     * <p>The password is the point: an unattended session that can silently move
     * the login address to one the attacker controls, then trigger a reset, owns
     * the account. It is re-checked here even though the caller is already
     * authenticated.
     */
    void changeLogin(UUID customerId, String newLogin, String currentPassword);

    /** Closes the account and strips its personal data, retaining the row. */
    void closeAccount(UUID customerId);

    /** The segments this customer belongs to — OCC's customer groups. */
    List<CustomerGroup> groups(UUID customerId);

    record CustomerGroup(String code, String name) {}
}
