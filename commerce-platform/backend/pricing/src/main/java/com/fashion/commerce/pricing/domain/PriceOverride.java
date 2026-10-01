package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.PriceOverrideCommand;
import com.fashion.commerce.pricing.api.PricingContext;
import com.fashion.commerce.pricing.api.RuleScopeType;
import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * A negotiated SKU price for one party, and nothing else.
 *
 * <p>This table is meant to stay small, and that is a design constraint rather
 * than an expectation. An organization entitled to 50,000 SKUs that argued
 * about thirty of them has thirty rows here; the other 49,970 prices come from
 * a market price and a rule. Anything expressible as "all products", a
 * category, a brand or a collection belongs in {@link PriceRule}, where it is
 * one row instead of thousands — and stays correct when the catalogue grows.
 *
 * <p>It outranks every rule. A price two parties sat down and agreed on is not
 * something a percentage should be able to beat.
 */
@Entity
@Table(name = "price_override")
public class PriceOverride extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 20)
    private RuleScopeType scopeType;

    @Column(name = "customer_id") private UUID customerId;
    @Column(name = "organization_id") private UUID organizationId;
    @Column(name = "contract_id") private UUID contractId;

    @Column(name = "sku_id", nullable = false) private UUID skuId;
    @Column(name = "currency_code", nullable = false, length = 3) private String currencyCode;
    @Column(name = "fixed_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal fixedPrice;
    @Column(name = "list_price", precision = 19, scale = 4) private BigDecimal listPrice;

    @Column(name = "min_quantity") private Integer minQuantity;
    @Column(name = "max_quantity") private Integer maxQuantity;
    @Column(name = "reason", length = 500) private String reason;
    @Column(name = "priority", nullable = false) private int priority;

    @Column(name = "valid_from") private Instant validFrom;
    @Column(name = "valid_to") private Instant validTo;
    @Column(name = "status", nullable = false, length = 20) private String status = "ACTIVE";
    @Column(name = "created_by", length = 120) private String createdBy;
    @Column(name = "updated_by", length = 120) private String updatedBy;

    protected PriceOverride() {}

    public static PriceOverride create(PriceOverrideCommand command, String actor) {
        PriceOverride override = new PriceOverride();
        override.apply(command, actor);
        override.createdBy = actor;
        return override;
    }

    public void revise(PriceOverrideCommand command, String actor) {
        if ("ARCHIVED".equals(status)) {
            throw new IllegalStateException("An archived override cannot be revised");
        }
        apply(command, actor);
    }

    public void changeStatus(String requested, String actor) {
        String next = requested == null ? "" : requested.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("DRAFT", "ACTIVE", "INACTIVE", "EXPIRED", "ARCHIVED").contains(next)) {
            throw new IllegalArgumentException("Unsupported override status: " + requested);
        }
        status = next;
        updatedBy = actor;
    }

    private void apply(PriceOverrideCommand command, String actor) {
        command.validate();
        scopeType = command.scopeType();
        customerId = command.scopeType() == RuleScopeType.CUSTOMER ? command.partyId() : null;
        organizationId = command.scopeType() == RuleScopeType.ORGANIZATION ? command.partyId() : null;
        contractId = command.scopeType() == RuleScopeType.CONTRACT ? command.partyId() : null;
        skuId = command.skuId();
        currencyCode = command.currencyCode().trim().toUpperCase(Locale.ROOT);
        fixedPrice = command.fixedPrice();
        listPrice = command.listPrice();
        minQuantity = command.minQuantity();
        maxQuantity = command.maxQuantity();
        reason = command.reason();
        priority = command.priority();
        validFrom = command.validFrom();
        validTo = command.validTo();
        updatedBy = actor;
    }

    public boolean isValidAt(Instant at) {
        return "ACTIVE".equals(status)
            && (validFrom == null || !at.isBefore(validFrom))
            && (validTo == null || at.isBefore(validTo));
    }

    public boolean applies(PricingContext context, UUID requestedSku, int quantity) {
        return skuId.equals(requestedSku)
            && currencyCode.equalsIgnoreCase(context.currencyCode())
            && isValidAt(context.at())
            && coversQuantity(quantity)
            && context.matchesScope(scopeType, partyId());
    }

    private boolean coversQuantity(int quantity) {
        return (minQuantity == null || quantity >= minQuantity)
            && (maxQuantity == null || quantity <= maxQuantity);
    }

    public UUID partyId() {
        return switch (scopeType) {
            case CUSTOMER -> customerId;
            case ORGANIZATION -> organizationId;
            case CONTRACT -> contractId;
            default -> null;
        };
    }

    /**
     * Higher wins. Reuses the rule scope ranking so an override and a rule are
     * comparable on one scale — without it, "which is narrower, a contract
     * override or a customer rule" would be answered differently depending on
     * which code path asked.
     */
    public int specificity() { return scopeType.specificity(); }

    public RuleScopeType getScopeType() { return scopeType; }
    public UUID getCustomerId() { return customerId; }
    public UUID getOrganizationId() { return organizationId; }
    public UUID getContractId() { return contractId; }
    public UUID getSkuId() { return skuId; }
    public String getCurrencyCode() { return currencyCode; }
    public BigDecimal getFixedPrice() { return fixedPrice; }
    public BigDecimal getListPrice() { return listPrice; }
    public Integer getMinQuantity() { return minQuantity; }
    public Integer getMaxQuantity() { return maxQuantity; }
    public String getReason() { return reason; }
    public int getPriority() { return priority; }
    public Instant getValidFrom() { return validFrom; }
    public Instant getValidTo() { return validTo; }
    public String getStatus() { return status; }
}
