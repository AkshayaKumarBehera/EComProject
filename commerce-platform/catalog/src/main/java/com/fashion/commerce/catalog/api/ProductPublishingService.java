package com.fashion.commerce.catalog.api;

public interface ProductPublishingService {

    /**
     * Makes the product visible in one store.
     *
     * <p>Runs mandatory-attribute validation first. Publishing is the last point
     * at which an incomplete product can still be stopped cheaply — after this it
     * is a customer-visible PDP with blank spec rows, and in India several of
     * those fields (country of origin, net quantity, manufacturer) are legally
     * required rather than merely desirable.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException if attributes are missing
     */
    void publish(String productCode, String storeCode);

    void unpublish(String productCode, String storeCode);

    boolean isVisibleIn(String productCode, String storeCode);
}
