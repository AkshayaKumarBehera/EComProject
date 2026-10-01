package com.fashion.commerce.store.api;

import java.util.List;
import java.util.UUID;

/**
 * Which payment and delivery methods are enabled on a Website — {@code
 * website_payment_method}/{@code website_delivery_method} (V24), mirroring
 * {@code store_merchant_account}'s own ordered/enabled/default shape one
 * level down. Read and write live together for both, the same reasoning
 * {@link WebsiteLocalizationService} already gives for languages/currencies.
 */
public interface WebsiteCommerceMethodsService {

    /** {@code merchant_account} has no name column — gateway + merchant id is what identifies one. */
    record MerchantAccountRef(UUID id, String gateway, String merchantId, boolean active) {}

    record DeliveryModeRef(UUID id, String code, String name, boolean active) {}

    record PaymentMethodView(UUID id, UUID websiteId, UUID merchantAccountId, String gateway,
                             String merchantId, int displayOrder, boolean isDefault, boolean enabled) {}

    record DeliveryMethodView(UUID id, UUID websiteId, UUID deliveryModeId, String deliveryModeCode,
                              String deliveryModeName, int displayOrder, boolean isDefault, boolean enabled) {}

    List<MerchantAccountRef> availableMerchantAccounts();

    List<PaymentMethodView> paymentMethods(UUID websiteId);

    /**
     * The payment methods a checkout in this market may actually offer.
     *
     * <p>§20's chain: the store holds the merchant accounts, the website enables
     * a subset, and the market may narrow it further — India taking Razorpay and
     * COD while the US takes Stripe. A market with no override rows inherits the
     * website's set; one with rows offers only those.
     *
     * <p>Narrowing only. A market cannot enable a gateway the website has not,
     * because there is no merchant account behind it to route a payment through
     * — a configuration that saves and then fails at the moment money moves.
     */
    List<PaymentMethodView> paymentMethodsForMarket(UUID websiteId, UUID websiteMarketId);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 409 (code
     *         {@code website.payment_method_already_added}) if this
     *         merchant account is already enabled on this website.
     */
    PaymentMethodView addPaymentMethod(UUID websiteId, UUID merchantAccountId);

    void removePaymentMethod(UUID paymentMethodId);

    PaymentMethodView setDefaultPaymentMethod(UUID paymentMethodId);

    PaymentMethodView setPaymentMethodEnabled(UUID paymentMethodId, boolean enabled);

    List<DeliveryModeRef> availableDeliveryModes();

    List<DeliveryMethodView> deliveryMethods(UUID websiteId);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 409 (code
     *         {@code website.delivery_method_already_added}) if this
     *         delivery mode is already enabled on this website.
     */
    DeliveryMethodView addDeliveryMethod(UUID websiteId, UUID deliveryModeId);

    void removeDeliveryMethod(UUID deliveryMethodId);

    DeliveryMethodView setDefaultDeliveryMethod(UUID deliveryMethodId);

    DeliveryMethodView setDeliveryMethodEnabled(UUID deliveryMethodId, boolean enabled);
}
