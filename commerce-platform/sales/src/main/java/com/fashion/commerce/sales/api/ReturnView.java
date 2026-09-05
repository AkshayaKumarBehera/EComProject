package com.fashion.commerce.sales.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReturnView(UUID id, String code, String orderNumber, String status,
                         String reason, String refundDestination,
                         BigDecimal refundTotal, String creditNoteNumber,
                         Instant refundedAt, List<Line> lines) {

    public record Line(UUID id, UUID orderEntryId, String sku, String productName,
                       int quantity, BigDecimal refundAmount,
                       String qcOutcome, boolean restocked) {}
}
