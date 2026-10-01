package com.fashion.commerce.pricing.api;

import java.math.BigDecimal;
import java.math.MathContext;

/**
 * What a rule does to a price, as a closed set rather than a formula string.
 *
 * <p>A string expression would be unreviewable by the merchandiser who has to
 * approve it, unindexable by the query that has to find competing rules, and
 * unsafe to evaluate on input that reached us from an import. Six typed
 * operations cover the commercial vocabulary this platform actually sells in.
 *
 * <p>Direction is carried by the type, never by the sign of the value, so a
 * 20% discount is {@code PERCENT_DISCOUNT 20} and never {@code -20}. That is
 * what makes a stored {@code -20} a detectable error instead of a markup.
 */
public enum PriceAdjustmentType {

    PERCENT_DISCOUNT {
        @Override public BigDecimal apply(BigDecimal base, BigDecimal value) {
            return base.multiply(HUNDRED.subtract(value)).divide(HUNDRED, MATH);
        }
    },
    FIXED_DISCOUNT {
        @Override public BigDecimal apply(BigDecimal base, BigDecimal value) {
            return base.subtract(value);
        }
    },
    PERCENT_MARKUP {
        @Override public BigDecimal apply(BigDecimal base, BigDecimal value) {
            return base.multiply(HUNDRED.add(value)).divide(HUNDRED, MATH);
        }
    },
    FIXED_MARKUP {
        @Override public BigDecimal apply(BigDecimal base, BigDecimal value) {
            return base.add(value);
        }
    },
    /** Replaces the base entirely. The base price is irrelevant to the result. */
    FIXED_PRICE {
        @Override public BigDecimal apply(BigDecimal base, BigDecimal value) { return value; }
        @Override public boolean replacesBase() { return true; }
    },
    /** Multiplies: 0.8 is twenty percent off, 1.15 is a fifteen percent uplift. */
    PRICE_FACTOR {
        @Override public BigDecimal apply(BigDecimal base, BigDecimal value) {
            return base.multiply(value);
        }
    };

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    /** Enough digits that rounding is the rounding rule's decision, not arithmetic's. */
    private static final MathContext MATH = new MathContext(16);

    /**
     * @return the adjusted amount, never negative. A fixed discount larger than
     *         the price it is taken from is a configuration error, but clamping
     *         at zero is the only safe reading at resolution time: a negative
     *         price would flow into a cart total and pay the customer to shop.
     */
    public final BigDecimal applyTo(BigDecimal base, BigDecimal value) {
        BigDecimal adjusted = apply(base, value);
        return adjusted.signum() < 0 ? BigDecimal.ZERO : adjusted;
    }

    protected abstract BigDecimal apply(BigDecimal base, BigDecimal value);

    /** Whether the outcome ignores the base price, so no base is required. */
    public boolean replacesBase() { return false; }

    /** Whether the value is money and therefore meaningless without a currency. */
    public boolean isMonetary() {
        return this == FIXED_DISCOUNT || this == FIXED_MARKUP || this == FIXED_PRICE;
    }
}
