package com.fashion.commerce.sales.domain;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * The pipeline itself: it decides the order and owns nothing else.
 *
 * <p>Every arithmetic decision lives in a stage. This class exists so that the
 * order is readable in one place and changing it is a visible act, because the
 * order is behaviour — delivery quoted before pricing would freeze a stale
 * figure, and promotions applied before delivery could not zero it.
 */
@Service
class DefaultCartCalculationService implements CartCalculationService {

    private final CartLinePricingStage pricing;
    private final CartDeliveryStage delivery;
    private final CartPromotionStage promotions;

    DefaultCartCalculationService(CartLinePricingStage pricing, CartDeliveryStage delivery,
                                  CartPromotionStage promotions) {
        this.pricing = pricing;
        this.delivery = delivery;
        this.promotions = promotions;
    }

    @Override
    public CalculatedTotals calculate(Cart cart) {
        // 1. Validate and price every line, and tax it.
        CartLinePricingStage.LineTotals lines = pricing.apply(cart);

        // 2. Quote delivery against the subtotal those lines produced.
        BigDecimal deliveryCost = delivery.apply(cart, lines.subtotal());

        // 3. Apply vouchers to both, which may zero the delivery just quoted.
        CartPromotionStage.Applied applied =
            promotions.apply(cart, lines.subtotal(), deliveryCost);

        // 4. COD is a property of the payment method, not of the basket.
        BigDecimal codSurcharge = delivery.codSurcharge(cart);

        return new CalculatedTotals(lines.subtotal(), applied.discountTotal(),
            lines.taxTotal(), applied.deliveryCost(), codSurcharge);
    }
}
