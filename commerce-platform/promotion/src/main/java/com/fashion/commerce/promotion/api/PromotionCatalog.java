package com.fashion.commerce.promotion.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Promotions as a customer sees them: what is live on this site, and what it means. */
public interface PromotionCatalog {

    /**
     * @param type {@code all}, {@code product} or {@code order}, as OCC defines it.
     *             This platform's actions are order-level, so {@code product}
     *             legitimately returns nothing rather than the same list again.
     */
    List<PromotionView> published(UUID storeId, String type, String locale);

    Optional<PromotionView> byCode(UUID storeId, String code, String locale);

    /**
     * A promotion in customer-facing terms.
     *
     * <p>{@code promotionType} is OOTB's {@code productPromotion} /
     * {@code orderPromotion} discriminator, not this platform's action name.
     */
    record PromotionView(String code, String title, String description,
                         String promotionType, String firedMessage,
                         String couldFireMessage, Integer priority,
                         java.time.Instant startDate, java.time.Instant endDate,
                         boolean enabled) {}
}
