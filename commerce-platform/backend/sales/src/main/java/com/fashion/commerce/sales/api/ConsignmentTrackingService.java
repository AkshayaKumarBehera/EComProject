package com.fashion.commerce.sales.api;

import java.util.List;

/**
 * Applies a fulfilment partner's own progress reports to a parcel.
 *
 * <p>The inbound half of dispatch. A 3PL scanning a parcel out, or a vendor
 * finally labelling a drop-shipped order, is the only source of truth for
 * when it actually moved — we cannot observe it ourselves, and before this
 * existed nothing in the platform could advance an order past CONFIRMED at
 * all.
 *
 * <p>The four reports mirror what a warehouse can actually tell us, and are
 * the same set SAP Commerce's own {@code Warehouse2ProcessAdapter} settled on
 * ({@code COMPLETE} / {@code PARTIAL} / {@code CANCEL}, plus delivery, which
 * it leaves to the carrier): the parcel went, part of it went, none of it
 * went, or it arrived. A partner that can only report some of these simply
 * never calls the others.
 */
public interface ConsignmentTrackingService {

    /**
     * One line a warehouse could not fully fill.
     *
     * @param sku the line's SKU, as it was sent in the dispatch request
     * @param shortfall how many units could <em>not</em> be shipped — not the
     *                  number that were, because a partner counts what it is
     *                  missing and reporting the inverse invites an
     *                  off-by-everything error when a line is fully short
     */
    record Shortfall(String sku, int shortfall) {}

    /**
     * The parcel went, in full — SAP's {@code COMPLETE}.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 404 if no
     *         consignment has this code, 422 if it was never dispatched
     */
    void shipped(String consignmentCode, String carrier, String trackingId);

    /**
     * Part of the parcel went; the rest is on back order — SAP's
     * {@code PARTIAL}.
     *
     * <p>The short units are moved onto a new, unsourced consignment rather
     * than being dropped or silently cancelled: the customer ordered them and
     * has paid for them, so they remain owed until someone re-sources or
     * refunds them. The order does not reach SHIPPED while any part of it is
     * still owed.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 422 if a
     *         shortfall names a SKU not on the parcel, or exceeds what the
     *         parcel carried
     */
    void partiallyFulfilled(String consignmentCode, List<Shortfall> shortfalls,
                            String carrier, String trackingId);

    /**
     * None of it went and none of it will — SAP's {@code CANCEL}.
     *
     * <p>Distinct from a dispatch-time rejection: that one happens before we
     * ever tell the customer it is on its way, whereas this happens after,
     * and so leaves an order that has to be re-sourced or refunded.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 409 if the
     *         parcel has already shipped — a warehouse cannot un-send a parcel
     *         that is physically moving; that is a return
     */
    void cancelled(String consignmentCode, String reason);

    /** @throws com.fashion.commerce.shared.error.BusinessException 404/422 as {@link #shipped} */
    void delivered(String consignmentCode);
}
