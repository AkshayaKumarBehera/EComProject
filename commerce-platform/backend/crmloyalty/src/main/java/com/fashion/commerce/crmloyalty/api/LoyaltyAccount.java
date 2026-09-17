package com.fashion.commerce.crmloyalty.api;

import java.util.UUID;

/** Read model only; this is not yet a points ledger. */
public record LoyaltyAccount(UUID customerId, String tier, long availablePoints) {}
