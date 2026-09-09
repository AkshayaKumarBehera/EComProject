package com.fashion.commerce.user.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.*;

/**
 * A back-office operator.
 *
 * <p>Password-authenticated rather than OTP: staff sign in from a desk many
 * times a day, and an SMS per login is both slow and a per-message cost with no
 * security benefit over a strong password on an account that can be disabled
 * centrally.
 */
@Entity
@Table(name = "staff_user")
public class StaffUser extends BaseEntity {

    @Column(name = "email", nullable = false, length = 320)     private String email;
    @Column(name = "password_hash", nullable = false)           private String passwordHash;
    @Column(name = "first_name", nullable = false, length = 100) private String firstName;
    @Column(name = "last_name", length = 100)                    private String lastName;
    @Column(name = "status", nullable = false, length = 20)      private String status = "ACTIVE";
    @Column(name = "last_login_at")                              private Instant lastLoginAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "staff_role", joinColumns = @JoinColumn(name = "staff_user_id"))
    @Column(name = "role", nullable = false, length = 40)
    private Set<String> roles = new LinkedHashSet<>();

    protected StaffUser() {}

    public StaffUser(String email, String passwordHash, String firstName, String lastName) {
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.passwordHash = passwordHash;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getStatus() { return status; }
    public Set<String> getRoles() { return Collections.unmodifiableSet(roles); }

    public boolean isActive() { return "ACTIVE".equals(status); }

    public void grant(String role) { roles.add(role); }
    public void revoke(String role) { roles.remove(role); }
    public void changePassword(String hash) { this.passwordHash = hash; }
    public void suspend() { this.status = "SUSPENDED"; }
    public void reinstate() { this.status = "ACTIVE"; }
    public void recordLogin(Instant at) { this.lastLoginAt = at; }

    public String displayName() {
        return lastName == null || lastName.isBlank() ? firstName : firstName + " " + lastName;
    }
}
