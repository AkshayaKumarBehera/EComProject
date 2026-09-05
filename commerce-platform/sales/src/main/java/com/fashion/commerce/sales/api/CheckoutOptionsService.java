package com.fashion.commerce.sales.api;

import java.util.List;
import java.util.UUID;

public interface CheckoutOptionsService {

    /** Delivery modes this store offers, priced against the cart's current subtotal. */
    List<DeliveryOption> deliveryOptions(UUID cartId);

    /**
     * Every delivery mode a store offers, priced at its cheapest rung.
     *
     * <p>Distinct from {@link #deliveryOptions} because that one quotes against
     * a cart and there is no cart here — a client asking what a site supports is
     * asking about the store, not about a basket. The cost shown is the entry
     * rung, which is what "delivery from ₹99" means.
     */
    List<StoreDeliveryMode> deliveryModesFor(UUID storeId);

    record StoreDeliveryMode(String code, String name, String description,
                             java.math.BigDecimal fromCost, String currency,
                             int leadTimeDays) {}

    /** Payment methods, with COD disabled and explained when store policy forbids it. */
    List<PaymentMethodOption> paymentOptions(UUID cartId);
}
