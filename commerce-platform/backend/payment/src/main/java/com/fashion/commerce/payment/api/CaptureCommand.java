package com.fashion.commerce.payment.api;

import java.math.BigDecimal;

/** Moves previously authorised funds. */
public record CaptureCommand(GatewayRequest request) implements PaymentCommand {

    @Override public GatewayResult executeOn(PaymentGateway gateway) { return gateway.capture(request); }
    @Override public PaymentAction action() { return PaymentAction.CAPTURE; }
    @Override public BigDecimal amount() { return request.amount(); }
}
