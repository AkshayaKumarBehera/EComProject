package com.fashion.commerce.payment.api;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * A payment as the storefront needs to see it.
 *
 * <p>{@code gatewayParameters} carries whatever the provider requires the
 * browser to hold — for Razorpay, the order id and the publishable key that
 * Checkout opens with. It exists because Razorpay authorises in the customer's
 * browser rather than on the server, so the server's job is to hand over the
 * handle and then wait for the webhook.
 *
 * <p>Only publishable values ever appear here. The key secret and the webhook
 * secret never leave the server.
 */
public record PaymentView(UUID transactionId, UUID orderId, String status,
                          String gateway, String methodType, String currency,
                          BigDecimal requestedAmount, BigDecimal capturedAmount,
                          BigDecimal refundedAmount, String gatewayReference,
                          Map<String, String> gatewayParameters) {}
