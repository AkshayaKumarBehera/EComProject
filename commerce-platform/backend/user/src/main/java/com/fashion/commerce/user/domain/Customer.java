package com.fashion.commerce.user.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import com.fashion.commerce.shared.error.BusinessException;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * A shopper.
 *
 * <p>Phone is the primary login identifier — the common case in Indian D2C,
 * where OTP login removes the password from the critical path entirely. Email
 * and password are both optional and secondary, which is why
 * {@code passwordHash} is nullable rather than defaulted.
 */
@Entity
@Table(name = "customer")
public class Customer extends BaseEntity {

    @Column(name = "email", nullable = false, length = 254) private String email;
    @Column(name = "phone", length = 20)                    private String phone;
    @Column(name = "password_hash", length = 200)           private String passwordHash;

    @Column(name = "customer_type", nullable = false, length = 20) private String customerType = "REGISTERED";
    @Column(name = "status",        nullable = false, length = 20) private String status = "ACTIVE";

    @Column(name = "first_name", length = 80) private String firstName;
    @Column(name = "last_name",  length = 80) private String lastName;

    @Column(name = "preferred_locale", length = 20) private String preferredLocale;
    @Column(name = "registered_store_id")           private UUID registeredStoreId;

    @Column(name = "default_shipping_address_id") private UUID defaultShippingAddressId;
    @Column(name = "default_billing_address_id")  private UUID defaultBillingAddressId;

    @Column(name = "phone_verified", nullable = false) private boolean phoneVerified;
    @Column(name = "email_verified", nullable = false) private boolean emailVerified;
    @Column(name = "last_login_at")                    private Instant lastLoginAt;

    protected Customer() {}

    public Customer(String email, String phone, UUID registeredStoreId) {
        this.email = email;
        this.phone = phone;
        this.registeredStoreId = registeredStoreId;
    }

    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getPasswordHash() { return passwordHash; }
    public String getStatus() { return status; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public boolean isPhoneVerified() { return phoneVerified; }
    public boolean isEmailVerified() { return emailVerified; }
    public Instant getLastLoginAt() { return lastLoginAt; }
    public UUID getDefaultShippingAddressId() { return defaultShippingAddressId; }
    public UUID getDefaultBillingAddressId() { return defaultBillingAddressId; }

    public boolean isActive() { return "ACTIVE".equals(status); }
    public boolean hasPassword() { return passwordHash != null; }

    public void setName(String firstName, String lastName) {
        this.firstName = firstName;
        this.lastName = lastName;
    }

    public void setEmail(String email) {
        // Changing the address un-verifies it: the new one has not been proven,
        // and a verified flag carried over would make it a password-reset route.
        if (!email.equalsIgnoreCase(this.email)) this.emailVerified = false;
        this.email = email;
    }

    public void setPreferredLocale(String locale) { this.preferredLocale = locale; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void markPhoneVerified() { this.phoneVerified = true; }
    public void markEmailVerified() { this.emailVerified = true; }
    public void recordLogin() { this.lastLoginAt = Instant.now(); }
    public void disable() {
        if ("CLOSED".equals(status)) {
            throw BusinessException.conflict("customer.closed", "A closed account cannot be disabled");
        }
        this.status = "DISABLED";
    }

    /** Reverses {@link #disable}. Never reverses {@link #close} — that one has already scrubbed the row. */
    public void enable() {
        if ("CLOSED".equals(status)) {
            throw BusinessException.conflict("customer.closed",
                "A closed account cannot be reactivated — its personal data has already been removed");
        }
        this.status = "ACTIVE";
    }

    /**
     * Closes the account and strips the personal data from it.
     *
     * <p>Deliberately not a row delete. {@code customer_order.customer_id} has no
     * ON DELETE clause, so deleting a customer who has ever ordered fails
     * outright — and even where it would succeed, the order is a tax record: GST
     * invoices must be retained for 72 months under section 36 of the CGST Act,
     * and an invoice whose buyer has been erased is not a retained invoice.
     *
     * <p>So the row survives to carry those references, holding nothing that
     * identifies a person. The email is replaced rather than nulled because the
     * column is NOT NULL and the unique index is on registered addresses; a
     * per-id placeholder keeps both satisfied without colliding.
     */
    public void close() {
        this.status = "CLOSED";
        this.email = "closed+" + getId() + "@invalid";
        this.phone = null;
        this.firstName = null;
        this.lastName = null;
        this.passwordHash = null;
        this.emailVerified = false;
        this.phoneVerified = false;
    }

    public void setDefaultShippingAddressId(UUID id) { this.defaultShippingAddressId = id; }
    public void setDefaultBillingAddressId(UUID id)  { this.defaultBillingAddressId = id; }
}
