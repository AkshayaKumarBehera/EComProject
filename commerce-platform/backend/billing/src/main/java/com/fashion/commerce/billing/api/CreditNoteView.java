package com.fashion.commerce.billing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreditNoteView(UUID id, String noteNumber, String againstInvoice,
                             String taxTreatment, BigDecimal taxableValue,
                             BigDecimal cgstAmount, BigDecimal sgstAmount,
                             BigDecimal igstAmount, BigDecimal totalAmount,
                             Instant issuedAt) {}
