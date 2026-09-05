package com.fashion.commerce.pricing.api;

import com.fashion.commerce.shared.money.Money;

/** MRP is carried so the storefront can render a strike-through and a saving. */
public record ResolvedPrice(Money amount, Money mrp, Integer discountPercent) {

    public static ResolvedPrice of(Money amount, Money mrp) {
        Integer pct = null;
        if (mrp != null && mrp.amount().signum() > 0 && mrp.compareTo(amount) > 0) {
            pct = mrp.amount().subtract(amount.amount())
                     .multiply(java.math.BigDecimal.valueOf(100))
                     .divide(mrp.amount(), 0, java.math.RoundingMode.HALF_UP)
                     .intValue();
        }
        return new ResolvedPrice(amount, mrp, pct);
    }
}
