package com.fashion.commerce.pricing.api;

import com.fashion.commerce.shared.context.CommerceContext;

import java.time.Instant;
import java.util.UUID;

/**
 * Builds the trusted pricing context for a request.
 *
 * <p>One implementation, because the alternative already happened: the cart and
 * the product page each derived the customer's organization, groups and active
 * contract with their own copy of the same query. Two copies of the rule that
 * decides what a B2B customer pays is one copy too many — the day they disagree,
 * the price on the product page is not the price in the basket, and nothing
 * fails loudly enough to notice.
 */
public interface PricingContextFactory {

    /**
     * @param customerId the <em>authenticated</em> customer, or null for a guest.
     *        Never a value taken from a request body or header: everything this
     *        derives from it decides money.
     */
    PricingContext forCustomer(CommerceContext commerce, UUID customerId, Instant at);

    /** For a cart, whose organization is frozen onto it at creation. */
    PricingContext forCart(UUID storeId, UUID websiteId, UUID websiteMarketId, UUID marketId,
                           UUID channelId, String country, String currency,
                           UUID customerId, UUID organizationId, Instant at);
}
