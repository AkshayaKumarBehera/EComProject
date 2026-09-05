package com.fashion.commerce.promotion.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Vouchers on a cart.
 *
 * <p>A voucher is a coupon code the customer typed. Attaching one is not the
 * same as discounting: the code has to name a live coupon, inside its window,
 * within its redemption caps, whose promotion this platform can actually
 * evaluate. A code that passes all of that and still discounts nothing would be
 * worse than a rejection — the customer sees "applied" and no money off.
 */
public interface VoucherService {

    /** Validates the code and attaches it. Throws rather than attaching a no-op. */
    VoucherView apply(UUID cartId, UUID storeId, UUID customerId,
                      String code, BigDecimal orderValue);

    /**
     * The vouchers on this cart, with what each is actually taking off.
     *
     * <p>{@code orderValue} is required rather than optional: without it
     * {@code appliedValue} can only ever be zero, and a list showing "₹0 off"
     * beside a cart that is visibly discounted contradicts itself.
     */
    List<VoucherView> applied(UUID cartId, BigDecimal orderValue);

    void remove(UUID cartId, String code);

    Optional<VoucherView> describe(UUID storeId, String code);

    /**
     * What the attached vouchers take off this cart.
     *
     * <p>Recomputed from the current subtotal every time the cart is calculated,
     * never stored: a percentage voucher on a cart whose contents changed must
     * not keep discounting the amount it was worth when it was applied.
     */
    Discount discountFor(UUID cartId, UUID storeId, BigDecimal orderValue,
                         BigDecimal deliveryCost);

    /**
     * {@code freeDelivery} is separate from {@code amount} because the two come
     * off different lines of the total, and folding delivery relief into the
     * order discount makes the arithmetic on the confirmation screen wrong.
     */
    record Discount(BigDecimal amount, boolean freeDelivery) {
        public static Discount none() {
            return new Discount(BigDecimal.ZERO, false);
        }
    }

    /**
     * The promotions that actually fired on this cart, with what each took off.
     *
     * <p>Derived rather than stored, and only promotions that genuinely applied
     * appear: listing one that did not fire, beside a total it did not change,
     * is how a customer concludes they were charged wrongly.
     */
    List<AppliedPromotion> firedFor(UUID cartId, UUID storeId, BigDecimal orderValue);

    record AppliedPromotion(String promotionCode, String firedMessage,
                            BigDecimal amount, String voucherCode) {}

    /** {@code VoucherWsDTO}. {@code value} is the raw figure, {@code valueString} the label. */
    record VoucherView(String code, String name, String description,
                       String voucherCode, BigDecimal value, String valueString,
                       boolean freeShipping, BigDecimal appliedValue) {}
}
