package com.fashion.commerce.marketplace.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Future settlement boundary; no payout or accounting side effect exists yet. */
public interface SellerSettlementService {

    List<SettlementSummary> settlements(UUID sellerId, LocalDate from, LocalDate to);

    record SettlementSummary(UUID id, UUID sellerId, String currency, String status) {}
}
