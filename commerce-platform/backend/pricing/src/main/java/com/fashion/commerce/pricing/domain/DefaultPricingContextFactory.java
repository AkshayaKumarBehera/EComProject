package com.fashion.commerce.pricing.domain;

import com.fashion.commerce.pricing.api.CustomerPriceType;
import com.fashion.commerce.pricing.api.PricingContext;
import com.fashion.commerce.pricing.api.PricingContextFactory;
import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.user.api.CustomerPricingDirectory;
import com.fashion.commerce.user.api.CustomerPricingIdentity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
class DefaultPricingContextFactory implements PricingContextFactory {

    private final CustomerPricingDirectory customers;
    private final JdbcTemplate jdbc;

    DefaultPricingContextFactory(CustomerPricingDirectory customers, JdbcTemplate jdbc) {
        this.customers = customers;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public PricingContext forCustomer(CommerceContext commerce, UUID customerId, Instant at) {
        CustomerPricingIdentity identity = customers.identityFor(customerId);
        return build(commerce.storeId(), commerce.websiteId(), commerce.websiteMarketId(),
            commerce.marketId(), commerce.channelId(), commerce.country(), commerce.currency(),
            identity, at);
    }

    @Override
    @Transactional(readOnly = true)
    public PricingContext forCart(UUID storeId, UUID websiteId, UUID websiteMarketId, UUID marketId,
                                  UUID channelId, String country, String currency,
                                  UUID customerId, UUID organizationId, Instant at) {
        CustomerPricingIdentity identity = customers.identityFor(customerId);
        // The cart's own organization wins over the customer's current one. A
        // basket started on behalf of a business must keep pricing as that
        // business even if the buyer's account is moved mid-session, or the
        // totals would change underneath a quote that had already been given.
        if (organizationId != null && !organizationId.equals(identity.organizationId())) {
            identity = new CustomerPricingIdentity(customerId, organizationId,
                identity.organizationAncestorIds(), identity.customerSegmentIds());
        }
        return build(storeId, websiteId, websiteMarketId, marketId, channelId, country, currency,
            identity, at);
    }

    private PricingContext build(UUID storeId, UUID websiteId, UUID websiteMarketId, UUID marketId,
                                 UUID channelId, String country, String currency,
                                 CustomerPricingIdentity identity, Instant at) {
        UUID contractId = activeContract(identity.organizationId(), marketId, currency);
        return new PricingContext(storeId, websiteId, websiteMarketId, marketId, country, currency,
            channelId, identity.customerId(),
            identity.isBusinessBuyer() ? CustomerPriceType.B2B : CustomerPriceType.B2C,
            identity.customerSegmentIds(), identity.organizationId(),
            identity.organizationAncestorIds(), contractId, at, false);
    }

    /**
     * The narrowest active contract for this organization, market and currency.
     *
     * <p>Server-derived, never supplied: a contract id arriving from a browser
     * would be a request to be charged somebody else's negotiated rate. Id is
     * the final tie-break so duplicate legacy rows resolve the same way twice.
     */
    private UUID activeContract(UUID organizationId, UUID marketId, String currency) {
        if (organizationId == null) return null;
        List<UUID> found = jdbc.query("""
            SELECT id FROM b2b_contract
             WHERE organization_id = ? AND status = 'ACTIVE'
               AND (market_id IS NULL OR market_id = ?)
               AND (currency IS NULL OR currency = ?)
               AND (valid_from IS NULL OR valid_from <= now())
               AND (valid_to IS NULL OR valid_to > now())
             ORDER BY (market_id IS NOT NULL) DESC, (currency IS NOT NULL) DESC,
                      valid_from DESC NULLS LAST, id
             LIMIT 1
            """, (rs, n) -> rs.getObject(1, UUID.class), organizationId, marketId, currency);
        return found.isEmpty() ? null : found.get(0);
    }
}
