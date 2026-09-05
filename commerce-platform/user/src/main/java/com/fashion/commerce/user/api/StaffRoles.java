package com.fashion.commerce.user.api;

import java.util.Set;

/**
 * The roles a back-office account can hold.
 *
 * <p>Four rather than one, because the separation is what makes the audit trail
 * mean something: if everyone is an administrator, "who could have done this"
 * always answers "anyone".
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

    public static final Set<String> ALL =
        Set.of(ADMIN, MERCHANDISER, INVENTORY, CUSTOMER_SERVICE);

    private StaffRoles() {}
}
