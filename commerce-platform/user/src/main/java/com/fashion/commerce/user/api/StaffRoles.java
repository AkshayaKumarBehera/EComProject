package com.fashion.commerce.user.api;

import java.util.Set;

/**
 * The roles a back-office account can hold.
 *
 * <p>Seven rather than one, because the separation is what makes the audit
 * trail mean something: if everyone is an administrator, "who could have
 * done this" always answers "anyone".
 */
public final class StaffRoles {

    /** Everything, including managing other operators. Kept deliberately rare. */
    public static final String ADMIN = "ADMIN";

    /** Products, categories, attributes, media and prices. */
    public static final String MERCHANDISER = "MERCHANDISER";

    /** Stock receipts, counts and safety stock. Separate from merchandising
     *  because the person counting a shelf should not be able to reprice it. */
    public static final String INVENTORY = "INVENTORY";

    /** Orders and customers, for support. No catalogue write access. */
    public static final String CUSTOMER_SERVICE = "CUSTOMER_SERVICE";

    /**
     * Takes a promotion live, pauses or retires it. Separate from MERCHANDISER
     * (who can author one) so the person who wrote a discount is not also the
     * one who decided it was fit to run. Named in the V20 permission-model seed
     * (PROMOTION_ACTIVATE) since before this role could actually be granted to
     * anyone; this is what finishes wiring it up.
     */
    public static final String MARKETING_MANAGER = "MARKETING_MANAGER";

    /**
     * Refunds and financial reporting. Same "seeded but never wired up" gap as
     * {@link #MARKETING_MANAGER} — named in the V20 permission model against
     * REPORT_VIEW and ORDER_REFUND, unassignable to any account until now.
     */
    public static final String FINANCE_MANAGER = "FINANCE_MANAGER";

    /** Read-only access to reports — its one and only permission, REPORT_VIEW. */
    public static final String REPORT_VIEWER = "REPORT_VIEWER";

    public static final Set<String> ALL = Set.of(ADMIN, MERCHANDISER, INVENTORY, CUSTOMER_SERVICE,
        MARKETING_MANAGER, FINANCE_MANAGER, REPORT_VIEWER);

    private StaffRoles() {}
}
