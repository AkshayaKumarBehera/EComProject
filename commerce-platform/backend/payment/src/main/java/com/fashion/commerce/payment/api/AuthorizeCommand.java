package com.fashion.commerce.payment.api;

import java.math.BigDecimal;

/** Reserves funds without moving them. */
public record AuthorizeCommand(GatewayRequest request) implements PaymentCommand {

    @Override public GatewayResult executeOn(PaymentGateway gateway) { return gateway.authorize(request); }
    @Override public PaymentAction action() { return PaymentAction.AUTHORIZATION; }
    @Override public BigDecimal amount() { return request.amount(); }
}
