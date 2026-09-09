package com.fashion.commerce.catalog.api;

import java.util.UUID;

/**
 * {@link ProductPublishingService}'s own shape, keyed by website id rather
 * than store code — a website is already addressed by id everywhere else it's
 * referenced (see {@code WebsiteAdminService}'s own javadoc), so there is no
 * website-code concept to resolve here the way {@code storeCode} needs one.
 */
public interface WebsiteProductPublishingService {

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException if
     *         attributes are missing, or the website id does not exist
     */
    void publish(String productCode, UUID websiteId);

    void unpublish(String productCode, UUID websiteId);

    boolean isVisibleIn(String productCode, UUID websiteId);
}
