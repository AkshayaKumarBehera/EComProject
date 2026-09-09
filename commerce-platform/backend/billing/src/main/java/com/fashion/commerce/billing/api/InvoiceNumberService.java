package com.fashion.commerce.billing.api;

import java.time.LocalDate;
import java.util.UUID;

public interface InvoiceNumberService {

    /**
     * Allocates the next invoice number for a registration in the financial year
     * containing {@code issueDate}.
     *
     * <p>Participates in the caller's transaction on purpose: if the order fails
     * after this point, the number must be returned rather than burned.
     *
     * @return e.g. {@code "WB/2026-27/000001"}
     */
    String allocate(UUID gstRegistrationId, LocalDate issueDate);

    /**
     * Allocates the next credit-note number for a registration.
     *
     * <p>Its own series, never sharing the invoice run. A credit note numbered
     * out of the invoice sequence leaves a gap in the invoice sequence, and the
     * two documents are filed separately under GSTR-1 anyway.
     *
     * @return e.g. {@code "WB-CN/2026-27/000001"}
     */
    String allocateCreditNote(UUID gstRegistrationId, LocalDate issueDate);
}
