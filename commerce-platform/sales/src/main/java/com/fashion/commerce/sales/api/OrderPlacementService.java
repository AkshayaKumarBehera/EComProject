package com.fashion.commerce.sales.api;

public interface OrderPlacementService {

    /**
     * Converts a calculated cart into an immutable order, reserving stock,
     * creating consignments and allocating a GST invoice number per consignment.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException if the cart is
     *         empty, stale, already ordered, or if stock is no longer available
     */
    OrderView place(PlaceOrderCommand command);
}
