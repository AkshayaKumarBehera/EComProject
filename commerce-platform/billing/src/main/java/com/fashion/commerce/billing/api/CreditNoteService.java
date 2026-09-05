package com.fashion.commerce.billing.api;

import java.util.Optional;
import java.util.UUID;

public interface CreditNoteService {

    /**
     * Issues the credit note for a refund.
     *
     * <p>Required by section 34 of the CGST Act rather than optional bookkeeping:
     * without one, the GST declared on the original invoice is never recovered.
     * It participates in the caller's transaction, so a refund that fails does
     * not leave a note behind claiming tax was reversed.
     */
    CreditNoteView issue(CreditNoteCommand command);

    Optional<CreditNoteView> forReturn(UUID returnRequestId);
}
