package com.fashion.commerce.user.persistence;

import com.fashion.commerce.user.domain.LoginFailure;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.UUID;

public interface LoginFailureRepository extends JpaRepository<LoginFailure, UUID> {

    /** Powers the lockout window — see {@code LoginThrottle}. */
    long countByIdentifierAndPrincipalAndCreatedAtAfter(String identifier, String principal, Instant since);
}
