package com.fashion.commerce.store.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Which payment methods a market may be paid with, and the check that enforces it.
 *
 * <p>Exists because two models ran side by side and never met: a cart stored a
 * payment <em>type</em> ({@code PREPAID}/{@code COD}) while a WebsiteMarket
 * configured <em>merchant accounts</em>. Nothing joined them, so a market could
 * restrict its gateways while the cart went on accepting any type — configuration
 * that reads as enforced and is not.
 *
 * <pre>
 *   PaymentMethod    COD, CARD, UPI, NET_BANKING   how the customer pays
 *         │
 *   MerchantAccount  Razorpay, Stripe, …           who processes it
 * </pre>
 *
 * <p>The market restricts methods. Routing a method to a particular account
 * stays optional, because several accounts commonly serve one method for
 * success-rate routing and failover.
 *
 * <h2>Read and enforce share one implementation</h2>
 *
 * {@link #availableFor} is what checkout renders; {@link #requireAvailable} is
 * what the write path calls. Two implementations of "may this market take a
 * card" would eventually disagree, and the disagreement reaches a customer as an
 * order taken by a method the market cannot actually settle.
 */
public interface PaymentEligibilityService {

    /**
     * One method a market offers.
     *
     * @param available false when the method is configured but currently
     *        unusable — COD above its cap, say. Returned rather than omitted so
     *        checkout can say why; a silently missing COD option is the single
     *        most common support question in Indian checkout.
     * @param merchantAccountId the account this method is pinned to, or null for
     *        "any account this market has".
     */
    record PaymentOption(String method, boolean prepaid, boolean available,
                         String unavailableReason, int displayOrder,
                         UUID merchantAccountId) {}

    /**
     * Every method this market offers, in display order.
     *
     * <p>{@code storeId} rather than the website alone, because a pre-market
     * context has a store and no website — and without it this service answers
     * "nothing is available" for every legacy cart, which turns enforcement into
     * an outage. The store is the floor; the website and market narrow it.
     *
     * <p>Ignores cart-specific limits such as the COD cap — those depend on a
     * basket, and this answers the question "what does this market support".
     * {@link #requireAvailable} applies the same list; the caller applies the
     * cart-dependent rules on top.
     */
    List<PaymentOption> availableFor(UUID storeId, UUID websiteId, UUID websiteMarketId);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 422 when this
     *         market does not offer the method. Called at cart selection and
     *         <em>again</em> at order placement: a market's configuration can
     *         change between the two, and an order placed on a method that was
     *         withdrawn meanwhile is money this platform cannot settle.
     */
    void requireAvailable(UUID storeId, UUID websiteId, UUID websiteMarketId, String paymentMethod);

    /** The account explicitly selected for this method, if the market pinned one. */
    Optional<UUID> routedAccount(UUID storeId, UUID websiteId, UUID websiteMarketId,
                                 String paymentMethod);
}
