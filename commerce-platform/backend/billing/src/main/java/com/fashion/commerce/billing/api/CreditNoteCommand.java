package com.fashion.commerce.billing.api;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * What a credit note has to reverse.
 *
 * <p>{@code taxAmount} is the tax actually charged on the returned lines, not a
 * recomputation from today's rate. A rate change between the sale and the return
 * is common, and a credit note that reverses a different amount than the invoice
 * charged leaves a permanent difference in the GST return.
 */
public record CreditNoteCommand(UUID returnRequestId, UUID consignmentId,
                                UUID gstRegistrationId, String againstInvoice,
                                String placeOfSupplyState, String taxTreatment,
                                BigDecimal taxableValue, BigDecimal taxAmount) {}
