package com.fashion.commerce.user.domain;

import com.fashion.commerce.shared.geo.AddressRules;
import com.fashion.commerce.shared.geo.RegionDirectory;
import com.fashion.commerce.user.api.*;
import com.fashion.commerce.user.persistence.AddressRepository;
import com.fashion.commerce.user.persistence.CustomerRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultAccountService implements AccountService {

    private final CustomerRepository customers;
    private final AddressRepository addresses;
    private final org.springframework.security.crypto.password.PasswordEncoder passwords;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final RegionDirectory regions;

    DefaultAccountService(CustomerRepository customers, AddressRepository addresses,
                          org.springframework.security.crypto.password.PasswordEncoder passwords,
                          org.springframework.jdbc.core.JdbcTemplate jdbc,
                          RegionDirectory regions) {
        this.regions = regions;
        this.customers = customers;
        this.addresses = addresses;
        this.passwords = passwords;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void changeLogin(UUID customerId, String newLogin, String currentPassword) {
        Customer customer = require(customerId);

        if (!customer.hasPassword()
                || !passwords.matches(currentPassword, customer.getPasswordHash())) {
            // Re-proved even though the caller holds a valid token: an unattended
            // session that can move the login address and then trigger a reset
            // owns the account outright.
            throw BusinessException.unauthorized("login.password_incorrect",
                "That password is not correct");
        }
        customers.findRegisteredByEmail(newLogin)
            .filter(other -> !other.getId().equals(customerId))
            .ifPresent(other -> {
                throw BusinessException.conflict("login.taken",
                    "That email is already in use");
            });

        // setEmail clears emailVerified, which is what we want: the new address
        // has not been proven, and carrying the flag over would make an
        // unverified address a password-reset route.
        customer.setEmail(newLogin.trim());
    }

    @Override
    @Transactional
    public void closeAccount(UUID customerId) {
        Customer customer = require(customerId);
        if ("CLOSED".equals(customer.getStatus())) return;   // already gone; not an error

        // Sessions first. Anonymising while a refresh token still works would
        // leave a live credential for an account nobody can identify.
        jdbc.update("DELETE FROM refresh_token WHERE customer_id = ?", customerId);
        addresses.deleteAll(addresses.findByCustomerIdOrderByCreatedAtAsc(customerId));
        customer.setDefaultShippingAddressId(null);
        customer.setDefaultBillingAddressId(null);
        customer.close();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerGroup> groups(UUID customerId) {
        require(customerId);
        return jdbc.query("""
            SELECT s.code, s.name FROM customer_segment_member m
              JOIN customer_segment s ON s.id = m.segment_id
             WHERE m.customer_id = ?
             ORDER BY s.code
            """, (rs, n) -> new CustomerGroup(rs.getString("code"), rs.getString("name")),
            customerId);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerProfile profile(UUID customerId) {
        return toProfile(require(customerId));
    }

    @Override
    @Transactional
    public CustomerProfile updateProfile(UUID customerId, String firstName, String lastName,
                                         String email, String preferredLocale) {
        Customer customer = require(customerId);

        if (email != null && !email.equalsIgnoreCase(customer.getEmail())) {
            customers.findRegisteredByEmail(email)
                .filter(other -> !other.getId().equals(customerId))
                .ifPresent(other -> {
                    throw BusinessException.conflict("profile.email_taken",
                        "That email is already in use");
                });
            customer.setEmail(email);   // clears emailVerified — see Customer.setEmail
        }
        customer.setName(firstName, lastName);
        if (preferredLocale != null) customer.setPreferredLocale(preferredLocale);
        return toProfile(customer);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AddressView> addresses(UUID customerId) {
        Customer customer = require(customerId);
        return addresses.findByCustomerIdOrderByCreatedAtAsc(customerId).stream()
            .map(a -> toView(a, customer)).toList();
    }

    @Override
    @Transactional
    public AddressView addAddress(UUID customerId, AddressCommand command) {
        Customer customer = require(customerId);

        Address address = new Address(customerId, command.recipientName(), command.phone(),
            command.line1(), command.city(), stateOf(command), command.postalCode())
            .label(command.label()).line2(command.line2()).landmark(command.landmark())
            .country(command.country());
        Address saved = addresses.save(address);

        // The first address becomes the default for both: a customer with exactly
        // one address should never be asked to choose one at checkout.
        if (customer.getDefaultShippingAddressId() == null) {
            customer.setDefaultShippingAddressId(saved.getId());
        }
        if (customer.getDefaultBillingAddressId() == null) {
            customer.setDefaultBillingAddressId(saved.getId());
        }
        return toView(saved, customer);
    }

    @Override
    @Transactional
    public AddressView updateAddress(UUID customerId, UUID addressId, AddressCommand command) {
        Address address = requireOwned(customerId, addressId);
        address.update(command.recipientName(), command.phone(), command.line1(),
            command.line2(), command.landmark(), command.city(), stateOf(command),
            command.postalCode(), command.country());
        return toView(address, require(customerId));
    }

    @Override
    @Transactional
    public void deleteAddress(UUID customerId, UUID addressId) {
        Address address = requireOwned(customerId, addressId);
        Customer customer = require(customerId);

        // Clear the pointers first: leaving a default pointing at a deleted row
        // would break checkout for this customer on their next visit.
        if (addressId.equals(customer.getDefaultShippingAddressId())) {
            customer.setDefaultShippingAddressId(null);
        }
        if (addressId.equals(customer.getDefaultBillingAddressId())) {
            customer.setDefaultBillingAddressId(null);
        }
        addresses.delete(address);
        // Historical orders are unaffected: they snapshot the address at placement
        // rather than referencing this row.
    }

    @Override
    @Transactional
    public void setDefaultShipping(UUID customerId, UUID addressId) {
        requireOwned(customerId, addressId);
        require(customerId).setDefaultShippingAddressId(addressId);
    }

    @Override
    @Transactional
    public void setDefaultBilling(UUID customerId, UUID addressId) {
        requireOwned(customerId, addressId);
        require(customerId).setDefaultBillingAddressId(addressId);
    }

    private Customer require(UUID customerId) {
        return customers.findById(customerId)
            .orElseThrow(() -> BusinessException.notFound("Customer", customerId));
    }

    /**
     * Ownership is part of the lookup, never a check afterwards. Another
     * customer's address id is indistinguishable from a non-existent one, which
     * is both correct and non-disclosing.
     */
    private Address requireOwned(UUID customerId, UUID addressId) {
        return addresses.findByIdAndCustomerId(addressId, customerId)
            .orElseThrow(() -> BusinessException.notFound("Address", addressId));
    }

    private static CustomerProfile toProfile(Customer c) {
        return new CustomerProfile(c.getId(), c.getEmail(), c.getPhone(),
            c.getFirstName(), c.getLastName(), c.isPhoneVerified(), c.isEmailVerified(),
            c.hasPassword(), null);
    }

    private static AddressView toView(Address a, Customer c) {
        return new AddressView(a.getId(), a.getLabel(), a.getRecipientName(), a.getPhone(),
            a.getLine1(), a.getLine2(), a.getLandmark(), a.getCity(), a.getState(),
            a.getPostalCode(), a.getCountry(),
            a.getId().equals(c.getDefaultShippingAddressId()),
            a.getId().equals(c.getDefaultBillingAddressId()));
    }

    /**
     * The state as stored: outside India, a region from the country's list is
     * stored by its name ("New York" for "NY"), so the book reads the same
     * whichever the form sent, and checkout resolves it back to the code tax
     * rates use. A country with no list keeps what was typed.
     */
    private String stateOf(AddressCommand command) {
        if (AddressRules.INDIA.equals(command.country())
                || !regions.hasRegions(command.country())) {
            return command.state();
        }
        return regions.require(command.country(), command.state(), "address.region")
            .map(RegionDirectory.Region::name).orElse("");
    }
}
