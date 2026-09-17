package com.fashion.commerce.crmloyalty.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Future loyalty boundary. Points, tiers, earn/burn rules and ledger semantics
 * must be designed together before an implementation is added.
 */
public interface LoyaltyService {

    Optional<LoyaltyAccount> account(UUID customerId);
}
