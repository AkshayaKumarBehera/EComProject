package com.fashion.commerce.billing.api;

import java.time.LocalDate;

/**
 * The Indian financial year, which runs 1 April to 31 March.
 *
 * <p>Not a cosmetic label: the GST invoice series restarts each financial year,
 * so an off-by-one here would continue last year's numbering into the new one —
 * visible only at filing time, months later.
 */
public final class FinancialYear {

    private FinancialYear() {}

    /** {@code 2026-08-20 → "2026-27"}, {@code 2026-02-15 → "2025-26"}. */
    public static String of(LocalDate date) {
        int startYear = date.getMonthValue() >= 4 ? date.getYear() : date.getYear() - 1;
        return "%d-%02d".formatted(startYear, (startYear + 1) % 100);
    }
}
