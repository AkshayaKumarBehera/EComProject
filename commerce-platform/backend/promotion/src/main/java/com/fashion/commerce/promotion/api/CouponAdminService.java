package com.fashion.commerce.promotion.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Creates and links coupons — the identity/eligibility object a customer
 * types at checkout, which activates one or more promotions via {@code
 * coupon_promotion}. A coupon on its own discounts nothing; it only matters
 * once linked to a promotion {@link PromotionAdminService} has published.
 *
 * <p>Only {@code SINGLE_CODE} coupons (the code the admin types in IS the
 * redeemable code) are supported here. {@code MULTI_CODE} — a batch of
 * distinct, signature-verified codes generated from {@code
 * code_generation_config} rather than stored row-per-code — is a separate,
 * bounded follow-up: it needs a real signing scheme, not a shortcut, and
 * single shared codes with a per-customer redemption cap already cover the
 * common "WELCOME10" campaign shape.
 */
public interface CouponAdminService {

    record CouponDetails(String name, boolean active, Instant startAt, Instant endAt,
                         Integer maxTotalRedemptions, Integer maxRedemptionsPerCustomer,
                         List<String> promotionCodes) {}

    record CouponView(String code, String name, String couponType, boolean active,
                      Instant startAt, Instant endAt, Integer maxTotalRedemptions,
                      Integer maxRedemptionsPerCustomer, List<String> promotionCodes,
                      long redemptionCount) {}

    List<CouponView> listAll();

    Optional<CouponView> find(String code);

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException if the code is taken, or any
     *         promotion code named in {@code details} does not exist
     */
    CouponView create(String code, CouponDetails details);

    void update(String code, CouponDetails details);

    void activate(String code);

    void deactivate(String code);

    record RedemptionRow(String couponCode, String promotionCode, long redemptions) {}

    /** Redemptions in the window, one row per coupon — a promotion linked to no coupon never appears. */
    List<RedemptionRow> redemptionReport(Instant from, Instant to);
}
