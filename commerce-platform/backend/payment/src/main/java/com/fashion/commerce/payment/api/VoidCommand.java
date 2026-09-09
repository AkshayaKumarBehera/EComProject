package com.fashion.commerce.payment.api;

import java.math.BigDecimal;

/** Releases an authorisation that will not be captured. */
public record VoidCommand(GatewayRequest request) implements PaymentCommand {

    @Override public GatewayResult executeOn(PaymentGateway gateway) { return gateway.voidAuthorization(request); }
    @Override public PaymentAction action() { return PaymentAction.VOID; }
    @Override public BigDecimal amount() { return request.amount(); }
}
