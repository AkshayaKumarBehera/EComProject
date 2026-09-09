package com.fashion.commerce.payment.api;

import java.math.BigDecimal;

/**
 * One payment operation, encapsulated as a command rather than a bare method
 * call on {@link PaymentGateway}.
 *
 * <p>Authorize, capture, refund and void differ only in which gateway method
 * they invoke and what ledger entry they produce — everything around that
 * (resolving which gateway a merchant account uses, recording the outcome,
 * publishing it) is identical. Without a command object that machinery has to
 * live in four call sites, and the first time one of them is fixed and the
 * other three are not, they quietly disagree about what "authorize" means.
 * A single executor can instead run any {@code PaymentCommand} the same way,
 * with the command supplying only what actually differs: which gateway
 * method to call, and which ledger entry the result becomes.
 *
 * <p>Sealed to the four operations a payment ledger actually models — see the
 * {@code entry_type} check constraint on {@code payment_transaction_entry}.
 * A gateway that needs a fifth kind of call is a schema change, not a new
 * implementation of this interface.
 */
public sealed interface PaymentCommand
    permits AuthorizeCommand, CaptureCommand, RefundCommand, VoidCommand {

    /** Runs this command against a resolved gateway. */
    GatewayResult executeOn(PaymentGateway gateway);

    /** What ledger entry type the outcome becomes. */
    PaymentAction action();

    /** The amount this command moves, or attempts to — recorded on the ledger entry. */
    BigDecimal amount();

    /** The request handed to the gateway, kept so a caller can log or inspect it. */
    GatewayRequest request();
}
