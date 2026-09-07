package com.fashion.commerce.user.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Looking a shopper up and acting on their account from the back office —
 * the search/list/status half. Profile, addresses and group membership
 * already exist on {@link AccountService}, which is scoped to one customer
 * by construction and works just as well for staff who already have that
 * customer's id; this exists only for what staff alone need: finding the
 * customer in the first place, and suspending or reinstating the account.
 */
public interface CustomerAdminService {

    record CustomerSummary(UUID id, String email, String phone, String firstName, String lastName,
                           String status, Instant lastLoginAt) {}

    record CustomerAdminPage(List<CustomerSummary> items, long totalCount, int page, int size) {}

    CustomerAdminPage listAll(int page, int size, String q);

    Optional<CustomerSummary> find(UUID customerId);

    /** @throws com.fashion.commerce.shared.error.BusinessException if the account is already closed */
    void disable(UUID customerId);

    /** @throws com.fashion.commerce.shared.error.BusinessException if the account is closed */
    void enable(UUID customerId);
}
