package com.fashion.commerce.sales.domain;

import com.fashion.commerce.promotion.api.VoucherService;
import com.fashion.commerce.pricing.api.PromotionPolicy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Applies vouchers and promotions to the priced, delivery-quoted cart.
 *
 * <p>Last of the money stages, and necessarily so: a free-delivery voucher can
 * only zero a cost that has already been quoted, and a threshold voucher can only
 * be judged against a subtotal that is final.
 *
 * <p>Evaluated against the subtotal as it stands now, never trusted from when the
 * code was typed: a "₹200 off over ₹999" voucher has to stop discounting the
 * moment the customer drops below ₹999.
 */
@Component
class CartPromotionStage {

    private final VoucherService vouchers;

    CartPromotionStage(VoucherService vouchers) { this.vouchers = vouchers; }

    /** @param deliveryCost may be zeroed by a free-delivery voucher, so it is returned too */
    record Applied(BigDecimal discountTotal, BigDecimal deliveryCost) {}

    Applied apply(Cart cart, BigDecimal subtotal, BigDecimal deliveryCost) {
        // A cart-level voucher cannot be safely apportioned around a protected
        // contract line. Until selected-promotion allow-lists are modelled, both
        // restrictive policies fail closed and suppress cart promotions.
        boolean promotionProtected = cart.getEntries().stream().anyMatch(entry ->
            entry.getPromotionPolicy() == PromotionPolicy.NO_PROMOTIONS
                || entry.getPromotionPolicy() == PromotionPolicy.SELECTED_PROMOTIONS_ONLY);
        if (promotionProtected) {
            return new Applied(BigDecimal.ZERO, deliveryCost);
        }
        VoucherService.Discount discount = vouchers.discountFor(
            cart.getId(), cart.getStoreId(), subtotal, deliveryCost);
        return new Applied(discount.amount(),
            discount.freeDelivery() ? BigDecimal.ZERO : deliveryCost);
    }
}
