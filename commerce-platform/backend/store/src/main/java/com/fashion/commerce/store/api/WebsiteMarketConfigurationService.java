package com.fashion.commerce.store.api;

import java.util.List;
import java.util.UUID;

/**
 * The four collection overrides a Market may apply on a Website: payment
 * methods, delivery methods, sourcing warehouses and promotions.
 *
 * <p>Separate from {@link WebsiteMarketAdminService} because these are
 * relationship edits rather than edits to the WebsiteMarket record itself —
 * they carry no {@code expectedVersion}, since adding a payment method does not
 * conflict with someone else renaming the market.
 *
 * <h2>No rows means inherit</h2>
 *
 * An empty override set and a set of disabled rows are different states:
 *
 * <ul>
 *   <li>no rows — this market inherits the website's set</li>
 *   <li>rows present, all disabled — this market deliberately offers none</li>
 * </ul>
 *
 * {@link #resetToWebsiteDefault} therefore <em>deletes</em> the rows rather than
 * writing the parent's values into them. Copying would render identically in the
 * back office and behave differently forever after, because the market would
 * stop tracking the website.
 *
 * <h2>Subset rule</h2>
 *
 * A market may narrow its parent's set but never widen it. The store holds the
 * merchant accounts and the warehouses, so enabling something the store does not
 * have would save cleanly and then fail at checkout. Enforced at write time.
 *
 * <p>Every target is a bare {@code UUID}. The store module depends only on
 * {@code shared}, and {@code catalog} depends on {@code store}, so store can
 * never import a payment, inventory or promotion type.
 */
public interface WebsiteMarketConfigurationService {

    /** One overridden entry. {@code inherited} is true when the market has no override set at all. */
    record AssignmentView(UUID targetId, String code, String name,
                          boolean enabled, int order, boolean inherited) {}

    /** What the parent offers, so the back office can show what is being narrowed. */
    record AvailableView(UUID targetId, String code, String name) {}

    // ------------------------------------------------------------- payment

    List<AssignmentView> paymentMethods(UUID websiteId, UUID websiteMarketId);
    List<AvailableView> availablePaymentMethods(UUID websiteId, UUID websiteMarketId);
    void setPaymentMethods(UUID websiteId, UUID websiteMarketId, List<Assignment> assignments);

    /** Customer-facing payment methods (COD, CARD, UPI, ...), distinct from PSP accounts. */
    record PaymentOptionView(String method, boolean prepaid, boolean enabled, int order,
                             UUID merchantAccountId, boolean inherited) {}
    record PaymentOptionAssignment(String method, boolean enabled, int order,
                                   UUID merchantAccountId) {}
    List<PaymentOptionView> paymentOptions(UUID websiteId, UUID websiteMarketId);
    void setPaymentOptions(UUID websiteId, UUID websiteMarketId,
                           List<PaymentOptionAssignment> assignments);
    void resetPaymentOptions(UUID websiteId, UUID websiteMarketId);

    // ------------------------------------------------------------ delivery

    List<AssignmentView> deliveryMethods(UUID websiteId, UUID websiteMarketId);
    List<AvailableView> availableDeliveryMethods(UUID websiteId, UUID websiteMarketId);
    void setDeliveryMethods(UUID websiteId, UUID websiteMarketId, List<Assignment> assignments);

    // ----------------------------------------------------------- warehouse

    List<AssignmentView> warehouses(UUID websiteId, UUID websiteMarketId);
    List<AvailableView> availableWarehouses(UUID websiteId, UUID websiteMarketId);
    void setWarehouses(UUID websiteId, UUID websiteMarketId, List<Assignment> assignments);

    // ----------------------------------------------------------- promotion

    List<AssignmentView> promotions(UUID websiteId, UUID websiteMarketId);
    List<AvailableView> availablePromotions(UUID websiteId, UUID websiteMarketId);
    void setPromotions(UUID websiteId, UUID websiteMarketId, List<Assignment> assignments);

    /** One requested assignment. {@code order} is display order or priority per kind. */
    record Assignment(UUID targetId, boolean enabled, int order) {}

    /** Which override set to clear. */
    enum ConfigurationKind { PAYMENT_METHOD, DELIVERY_METHOD, WAREHOUSE, PROMOTION }

    /**
     * Removes the override so the market inherits the website again.
     *
     * <p>Deletes rows. It must not copy the parent's current values down — see
     * this type's own note on why those two are not the same thing.
     */
    void resetToWebsiteDefault(UUID websiteId, UUID websiteMarketId, ConfigurationKind kind);
}
