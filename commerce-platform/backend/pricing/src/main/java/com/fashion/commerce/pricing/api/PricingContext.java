package com.fashion.commerce.pricing.api;

import com.fashion.commerce.shared.context.CommerceContext;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Trusted inputs to price selection.
 *
 * <h2>Nothing here comes from the browser</h2>
 *
 * {@code organizationId}, {@code contractId} and {@code customerGroupIds}
 * decide what a customer pays. A storefront that could name them could name
 * somebody else's, and buy at a contract it never signed. Every one of these is
 * read by the backend from the authenticated customer, and no endpoint accepts
 * them as input.
 *
 * @param organizationGroupIds ancestors of {@code organizationId}, nearest
 *        first is not required — membership is a set test. The organization
 *        hierarchy already carries this relationship, so an "enterprise
 *        customers" deal is a rule on the ancestor node rather than a second
 *        grouping mechanism that would have to be kept in step with the first.
 * @param allowFxFallback reserved. No runtime FX fallback is implemented; FX
 *        prices are materialized by the explicit generation workflow. The flag
 *        exists so the capability has one place to land rather than being
 *        threaded through every signature later.
 */
public record PricingContext(
    UUID storeId,
    UUID websiteId,
    UUID websiteMarketId,
    UUID marketId,
    String countryCode,
    String currencyCode,
    UUID channelId,
    UUID customerId,
    CustomerPriceType customerType,
    Set<UUID> customerGroupIds,
    UUID organizationId,
    Set<UUID> organizationGroupIds,
    UUID contractId,
    Instant at,
    boolean allowFxFallback
) {
    public PricingContext {
        if (currencyCode == null || currencyCode.isBlank()) {
            throw new IllegalArgumentException("currencyCode is required");
        }
        currencyCode = currencyCode.trim().toUpperCase(java.util.Locale.ROOT);
        customerType = customerType == null ? CustomerPriceType.B2C : customerType;
        customerGroupIds = customerGroupIds == null ? Set.of() : Set.copyOf(customerGroupIds);
        organizationGroupIds = organizationGroupIds == null
            ? Set.of() : Set.copyOf(organizationGroupIds);
        at = at == null ? Instant.now() : at;
        if (contractId != null && organizationId == null) {
            throw new IllegalArgumentException("A contract requires an organization");
        }
    }

    /** A guest or signed-out shopper: market pricing and nothing customer-specific. */
    public static PricingContext anonymous(CommerceContext commerce, Instant at) {
        return new PricingContext(commerce.storeId(), commerce.websiteId(), commerce.websiteMarketId(),
            commerce.marketId(), commerce.country(), commerce.currency(), commerce.channelId(),
            null, CustomerPriceType.B2C, Set.of(), null, Set.of(), null, at, false);
    }

    /**
     * Whether a rule scope names somebody this context actually is.
     *
     * <p>Central because it is the security boundary of the whole rule engine:
     * every scope test in resolution goes through here, so there is one place to
     * read when asking whether a contract price can reach a customer who is not
     * on that contract.
     */
    public boolean matchesScope(RuleScopeType scope, UUID scopeId) {
        return switch (scope) {
            case GLOBAL -> true;
            case MARKET -> scopeId.equals(marketId);
            case CUSTOMER_GROUP -> customerGroupIds.contains(scopeId);
            case ORGANIZATION_GROUP -> organizationGroupIds.contains(scopeId);
            case ORGANIZATION -> scopeId.equals(organizationId);
            case CONTRACT -> scopeId.equals(contractId);
            case CUSTOMER -> scopeId.equals(customerId);
        };
    }
}
