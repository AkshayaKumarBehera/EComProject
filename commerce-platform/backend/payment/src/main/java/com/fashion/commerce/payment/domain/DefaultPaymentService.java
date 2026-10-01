package com.fashion.commerce.payment.domain;

import com.fashion.commerce.payment.api.*;
import com.fashion.commerce.payment.persistence.MerchantAccountRepository;
import com.fashion.commerce.payment.persistence.PaymentTransactionRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Service
class DefaultPaymentService implements PaymentService {

    private final PaymentTransactionRepository transactions;
    private final MerchantAccountRepository merchants;
    private final PaymentGatewayRegistry gateways;
    private final OutboxWriter outbox;
    private final ObjectMapper json;

    DefaultPaymentService(PaymentTransactionRepository transactions,
                          MerchantAccountRepository merchants,
                          PaymentGatewayRegistry gateways, OutboxWriter outbox,
                          ObjectMapper json) {
        this.json = json;
        this.transactions = transactions;
        this.merchants = merchants;
        this.gateways = gateways;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public PaymentView authorize(UUID orderId, UUID storeId, String methodType,
                                 BigDecimal amount, String currency) {
        return authorize(orderId, storeId, methodType, amount, currency, null);
    }

    @Override
    @Transactional
    public PaymentView authorize(UUID orderId, UUID storeId, String methodType,
                                 BigDecimal amount, String currency,
                                 UUID merchantAccountId) {
        var candidates = merchants.candidatesForStore(storeId, methodType, merchantAccountId);
        if (candidates.isEmpty()) {
            throw BusinessException.unprocessable("payment.no_merchant_account",
                "This store has no active merchant account for method '%s'; payment cannot be taken"
                    .formatted(methodType));
        }

        PaymentTransaction transaction = null;
        GatewayResult result = null;

        for (var merchant : candidates) {
            // A candidate naming a gateway that isn't currently enabled is
            // skipped, not fatal — the next account in priority order may
            // still be able to take the payment.
            PaymentGateway gateway = gateways.tryResolve(merchant.gateway()).orElse(null);
            if (gateway == null) continue;

            // The gateway is recorded on the transaction by the same name the
            // registry resolved it under — never the merchant account's raw
            // configured string — so a later capture, refund or void resolves
            // the identical bean even if that string's casing were ever loose.
            PaymentTransaction attempt = transactions.save(new PaymentTransaction(
                orderId, gateway.name(), merchant.id(), methodType, currency, amount));

            // Derived from the attempt's own transaction id, so a retry of
            // this same attempt reuses the key and the provider replays
            // rather than charging again; a fresh candidate gets a fresh key
            // because it is, to the provider, a different request entirely.
            String requestId = "auth-" + attempt.getId();

            PaymentCommand command = new AuthorizeCommand(new GatewayRequest(requestId,
                merchant.merchantId(), orderId, orderId.toString(), amount, currency,
                methodType, null, null));

            GatewayResult attemptResult = dispatch(command, gateway);
            record(attempt, command, attemptResult);
            transaction = attempt;
            result = attemptResult;

            // Only a gateway-side ERROR is worth trying the next account. A
            // DECLINE is the customer's card, not the gateway — retrying it
            // against a different PSP would not change that outcome, and
            // REVIEW/ACCEPT are not failures at all.
            if (attemptResult.outcome() != GatewayResult.Outcome.ERROR) break;
        }

        if (transaction == null) {
            throw BusinessException.unprocessable("payment.no_merchant_account",
                "This store has no available merchant account for method '%s'; every configured "
                    + "gateway for it is currently disabled".formatted(methodType));
        }
        publishOutcome(transaction, result);
        return view(transaction);
    }

    @Override
    @Transactional
    public PaymentView capture(UUID transactionId) {
        PaymentTransaction transaction = require(transactionId);
        if (!"AUTHORIZED".equals(transaction.getStatus())) {
            throw BusinessException.conflict("payment.not_authorized",
                "Only an authorised payment can be captured; this one is "
                    + transaction.getStatus());
        }
        var merchant = requireMerchant(transaction);
        String requestId = "cap-" + transactionId;

        PaymentCommand command = new CaptureCommand(new GatewayRequest(requestId,
            merchant.merchantId(), transaction.getOrderId(), transaction.getOrderId().toString(),
            transaction.getRequestedAmount(), transaction.getCurrency(),
            transaction.getMethodType(), null, latestReference(transaction)));

        GatewayResult result = dispatch(command, gatewayFor(transaction));
        record(transaction, command, result);
        return view(transaction);
    }

    @Override
    @Transactional
    public PaymentView refund(UUID transactionId, BigDecimal amount) {
        PaymentTransaction transaction = require(transactionId);

        if (amount == null || amount.signum() <= 0) {
            throw BusinessException.unprocessable("payment.invalid_amount",
                "A refund amount must be positive");
        }
        // Checked against the ledger rather than against the order total: partial
        // refunds accumulate, and only the entries know how much is left.
        if (amount.compareTo(transaction.refundableAmount()) > 0) {
            throw BusinessException.unprocessable("payment.refund_exceeds_capture",
                "Refund of %s exceeds the %s still refundable"
                    .formatted(amount, transaction.refundableAmount()));
        }

        // The account that received the money is the only one that can return it,
        // so the merchant comes from the transaction, never from current config.
        var merchant = requireMerchant(transaction);
        String requestId = "rfnd-" + transactionId + "-" + transaction.getEntries().size();

        PaymentCommand command = new RefundCommand(new GatewayRequest(requestId,
            merchant.merchantId(), transaction.getOrderId(), transaction.getOrderId().toString(),
            amount, transaction.getCurrency(), transaction.getMethodType(), null,
            latestReference(transaction)));

        GatewayResult result = dispatch(command, gatewayFor(transaction));
        record(transaction, command, result);
        return view(transaction);
    }

    @Override
    @Transactional
    public RefundReceipt refundAndRecord(UUID transactionId, BigDecimal amount) {
        PaymentView payment = refund(transactionId, amount);

        // Flushed so the entry has an id. Until the persistence context is
        // flushed the row exists only in memory and its identifier is null,
        // which is not something a caller can store a reference to.
        transactions.flush();

        PaymentTransaction transaction = require(transactionId);
        UUID entryId = transaction.getEntries().stream()
            .reduce((first, second) -> second)
            .map(PaymentTransactionEntry::getId)
            .orElseThrow(() -> new IllegalStateException(
                "A refund was posted but produced no ledger entry"));
        return new RefundReceipt(entryId, payment);
    }

    @Override
    @Transactional
    public PaymentView voidAuthorization(UUID transactionId) {
        PaymentTransaction transaction = require(transactionId);
        if (!"AUTHORIZED".equals(transaction.getStatus())) {
            throw BusinessException.conflict("payment.not_authorized",
                "Only an authorised payment can be voided");
        }
        var merchant = requireMerchant(transaction);
        String requestId = "void-" + transactionId;

        PaymentCommand command = new VoidCommand(new GatewayRequest(requestId,
            merchant.merchantId(), transaction.getOrderId(), transaction.getOrderId().toString(),
            transaction.getRequestedAmount(), transaction.getCurrency(),
            transaction.getMethodType(), null, latestReference(transaction)));

        GatewayResult result = dispatch(command, gatewayFor(transaction));
        record(transaction, command, result);
        return view(transaction);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentView byId(UUID transactionId) { return view(require(transactionId)); }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<PaymentView> forOrder(UUID orderId) {
        return transactions.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
            .findFirst().map(this::view);
    }

    // ------------------------------------------------------------- internals

    /**
     * Runs one command against one resolved gateway.
     *
     * <p>Every command passes through here, whatever it is and whatever
     * gateway it targets — the one place that would need to change to add,
     * say, uniform retry or timing around every provider call, instead of
     * four places that would each need to change identically.
     */
    private GatewayResult dispatch(PaymentCommand command, PaymentGateway gateway) {
        return command.executeOn(gateway);
    }

    /**
     * The gateway a transaction was authorised through, never re-resolved
     * from the merchant account's current configuration. A merchant account
     * can be repointed at a different aggregator after this transaction was
     * opened; a capture or refund still has to reach the one that actually
     * holds the money.
     */
    private PaymentGateway gatewayFor(PaymentTransaction transaction) {
        return gateways.resolve(transaction.getGateway());
    }

    /**
     * Every provider interaction becomes a row, whatever the outcome.
     *
     * <p>The gateway's own properties are kept rather than discarded. For
     * Razorpay they are what the browser needs to open Checkout, so throwing
     * them away meant the ledger recorded that a payment had started and
     * nothing could actually take it.
     */
    private void record(PaymentTransaction transaction, PaymentCommand command, GatewayResult result) {
        transaction.append(command.action().name(), command.amount(), result.outcome().name(),
            command.request().idempotencyKey(), result.gatewayReference(),
            writeProperties(result.properties()));
    }

    private String writeProperties(Map<String, String> properties) {
        try {
            return json.writeValueAsString(properties);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            return "{}";   // never worth failing a payment over
        }
    }

    /** The properties of the most recent entry that carried any. */
    private Map<String, String> latestProperties(PaymentTransaction transaction) {
        for (int i = transaction.getEntries().size() - 1; i >= 0; i--) {
            String raw = transaction.getEntries().get(i).getProperties();
            if (raw == null || raw.isBlank() || raw.equals("{}")) continue;
            try {
                return json.readValue(raw, new com.fasterxml.jackson.core.type.TypeReference<>() {});
            } catch (Exception e) {
                return Map.of();
            }
        }
        return Map.of();
    }

    /**
     * Publishes the authorisation outcome for the fulfilment process to consume.
     *
     * <p>Through the outbox rather than calling the process directly: payment
     * must not depend on fulfilment, and the signal must survive a failure of
     * whatever consumes it.
     */
    private void publishOutcome(PaymentTransaction transaction, GatewayResult result) {
        String eventType = switch (result.outcome()) {
            case ACCEPT -> "PaymentAuthorized";
            case REVIEW -> "PaymentPending";
            case DECLINE, ERROR -> "PaymentFailed";
        };
        outbox.publish("PAYMENT", transaction.getOrderId(), eventType, Map.of(
            "orderId", transaction.getOrderId().toString(),
            "transactionId", transaction.getId().toString(),
            "amount", transaction.getRequestedAmount().toPlainString(),
            "currency", transaction.getCurrency(),
            "reason", result.errorMessage() == null ? "" : result.errorMessage()));
    }

    private String latestReference(PaymentTransaction transaction) {
        return transaction.getEntries().stream()
            .filter(e -> e.getGatewayReference() != null)
            .reduce((first, second) -> second)
            .map(PaymentTransactionEntry::getGatewayReference)
            .orElse(null);
    }

    private MerchantAccountRepository.MerchantAccount requireMerchant(PaymentTransaction t) {
        return merchants.byId(t.getMerchantAccountId())
            .orElseThrow(() -> BusinessException.unprocessable("payment.merchant_unavailable",
                "The merchant account this payment was taken through is no longer available"));
    }

    private PaymentTransaction require(UUID id) {
        return transactions.findById(id)
            .orElseThrow(() -> BusinessException.notFound("PaymentTransaction", id));
    }

    private PaymentView view(PaymentTransaction t) {
        return new PaymentView(t.getId(), t.getOrderId(), t.getStatus(), t.getGateway(),
            t.getMethodType(), t.getCurrency(), t.getRequestedAmount(),
            t.capturedAmount(), t.refundedAmount(), latestReference(t), latestProperties(t));
    }
}
