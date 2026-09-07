package com.fashion.commerce.user.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * One wrong password guess, against one identifier, for one principal type.
 *
 * <p>Only failures are recorded — see {@code LoginThrottle} for the counting
 * rule this feeds, and the V21 migration comment for why staff and customer
 * are throttled independently even when they share an identifier.
 */
@Entity
@Table(name = "login_failure")
public class LoginFailure {

    @Id @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "identifier", nullable = false, length = 320) private String identifier;
    @Column(name = "principal", nullable = false, length = 20)   private String principal;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected LoginFailure() {}

    public LoginFailure(String identifier, String principal) {
        this.identifier = identifier;
        this.principal = principal;
        this.createdAt = Instant.now();
    }
}
