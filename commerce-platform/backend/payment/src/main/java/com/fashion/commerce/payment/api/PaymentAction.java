package com.fashion.commerce.payment.api;

/**
 * What kind of operation a {@link PaymentCommand} performs — and, not
 * coincidentally, the ledger entry type its outcome becomes. Keeping the two
 * in one place means a command's identity and its bookkeeping can never say
 * different things.
 */
public enum PaymentAction {
    AUTHORIZATION, CAPTURE, REFUND, VOID
}
