package com.fashion.commerce.payment.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.*;

/**
 * One payment attempt against one order.
 *
 * <p>{@code status} is a <em>projection</em> of the append-only entries, not an
 * independently mutable field. Nothing sets it directly; it is recomputed from
 * the ledger whenever an entry is added. A status that can be written on its own
 * eventually disagrees with the entries beneath it, and then nobody can say what
 * actually happened to the money.
 */
@Entity
@Table(name = "payment_transaction")
public class PaymentTransaction extends BaseEntity {

    @Column(name = "order_id", nullable = false) private UUID orderId;
    @Column(name = "gateway",  nullable = false, length = 40) private String gateway;
    @Column(name = "merchant_account_id")        private UUID merchantAccountId;
    @Column(name = "instrument_id")              private UUID instrumentId;
    @Column(name = "method_type", nullable = false, length = 20) private String methodType;
    @Column(name = "currency",    nullable = false, length = 3)  private String currency;
    @Column(name = "requested_amount", nullable = false) private BigDecimal requestedAmount;
    @Column(name = "status", nullable = false, length = 30) private String status = "PENDING";

    @OneToMany(mappedBy = "transaction", cascade = CascadeType.ALL)
    @OrderBy("createdAt ASC")
    private List<PaymentTransactionEntry> entries = new ArrayList<>();

    protected PaymentTransaction() {}

    public PaymentTransaction(UUID orderId, String gateway, UUID merchantAccountId,
                              String methodType, String currency, BigDecimal requestedAmount) {
        this.orderId = orderId;
        this.gateway = gateway;
        this.merchantAccountId = merchantAccountId;
        this.methodType = methodType;
        this.currency = currency;
        this.requestedAmount = requestedAmount;
    }

    public UUID getOrderId() { return orderId; }
    public String getGateway() { return gateway; }
    /** Frozen at authorisation: a refund must leave the account that received the money. */
    public UUID getMerchantAccountId() { return merchantAccountId; }
    public String getMethodType() { return methodType; }
    public String getCurrency() { return currency; }
    public BigDecimal getRequestedAmount() { return requestedAmount; }
    public String getStatus() { return status; }
    public List<PaymentTransactionEntry> getEntries() { return Collections.unmodifiableList(entries); }

    /**
     * Public rather than package-private: the provider adapters that call this
     * (Razorpay's and Stripe's webhook services) live in their own
     * {@code payment.domain.<provider>} subpackages, one per provider, not
     * beside this class. No other module can reach {@link PaymentTransaction}
     * at all — {@code payment.api} never exposes it — so this widening only
     * ever matters within {@code payment} itself.
     */
    public PaymentTransactionEntry append(String entryType, BigDecimal amount, String outcome,
                                          String requestId, String gatewayReference, String properties) {
        PaymentTransactionEntry entry = new PaymentTransactionEntry(this, entryType, amount,
            outcome, requestId, gatewayReference, properties);
        entries.add(entry);
        this.status = deriveStatus();
        return entry;
    }

    /** Sum of accepted entries of one type. Declines and errors move no money. */
    public BigDecimal totalOf(String entryType) {
        return entries.stream()
            .filter(e -> e.getEntryType().equals(entryType) && "ACCEPT".equals(e.getOutcome()))
            .map(PaymentTransactionEntry::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal capturedAmount()  { return totalOf("CAPTURE").add(totalOf("SALE")); }
    public BigDecimal refundedAmount()  { return totalOf("REFUND"); }
    public BigDecimal refundableAmount() { return capturedAmount().subtract(refundedAmount()); }

    /**
     * The ledger, read as a status. Order matters: a voided authorisation is not
     * "authorised", and a fully refunded capture is not "captured".
     */
    private String deriveStatus() {
        if (totalOf("VOID").signum() > 0) return "VOIDED";

        BigDecimal captured = capturedAmount();
        if (captured.signum() > 0) {
            BigDecimal refunded = refundedAmount();
            if (refunded.signum() == 0)                  return "CAPTURED";
            if (refunded.compareTo(captured) >= 0)       return "REFUNDED";
            return "PARTIALLY_REFUNDED";
        }
        if (totalOf("AUTHORIZATION").signum() > 0) return "AUTHORIZED";

        boolean anyDeclined = entries.stream()
            .anyMatch(e -> "DECLINE".equals(e.getOutcome()) || "ERROR".equals(e.getOutcome()));
        return anyDeclined ? "FAILED" : "PENDING";
    }
}
