package com.fashion.commerce.payment.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Rupee to paise conversion.
 *
 * <p>Razorpay takes integer paise, never decimal rupees: ₹1,500.00 is 150000.
 * Getting this wrong by a factor of a hundred is the classic first-integration
 * bug, and it fails in the expensive direction — a ₹1,500 order charged as
 * ₹150,000 — so the conversion lives in one tested place rather than inline at
 * each call site. Shared across providers (Stripe uses the same integer
 * minor-unit convention), so it stays here in {@code payment.domain} rather
 * than inside either provider's own subpackage — public so both can reach it.
 */
public final class Paise {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private Paise() {}

    public static long fromRupees(BigDecimal rupees) {
        if (rupees == null) throw new IllegalArgumentException("amount is required");
        // Reject rather than round: a sub-paise amount means an upstream
        // calculation is wrong, and silently rounding hides it.
        if (rupees.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(
                "Amount %s has sub-paise precision and cannot be charged".formatted(rupees));
        }
        return rupees.multiply(HUNDRED).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
    }

    public static BigDecimal toRupees(long paise) {
        return BigDecimal.valueOf(paise).divide(HUNDRED);
    }
}
