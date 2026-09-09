package com.fashion.commerce.payment.api;

import java.math.BigDecimal;

/** Returns captured funds, in whole or in part. */
public record RefundCommand(GatewayRequest request) implements PaymentCommand {

    @Override public GatewayResult executeOn(PaymentGateway gateway) { return gateway.refund(request); }
    @Override public PaymentAction action() { return PaymentAction.REFUND; }
    @Override public BigDecimal amount() { return request.amount(); }
}
