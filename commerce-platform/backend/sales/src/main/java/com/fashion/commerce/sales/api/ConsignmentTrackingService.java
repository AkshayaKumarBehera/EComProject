package com.fashion.commerce.sales.api;

/**
 * Applies a fulfilment partner's own progress reports to a parcel.
 *
 * <p>The inbound half of dispatch. A 3PL scanning a parcel out, or a vendor
 * finally labelling a drop-shipped order, is the only source of truth for
 * when it actually moved — we cannot observe it ourselves, and before this
 * existed nothing in the platform could advance an order past CONFIRMED at
 * all.
 */
public interface ConsignmentTrackingService {

    /**
     * Records a carrier booking made after dispatch — the drop-ship case,
     * where the vendor labels on its own schedule — and marks the parcel
     * shipped.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 404 if no
     *         consignment has this code, 422 if it was never dispatched
     */
    void shipped(String consignmentCode, String carrier, String trackingId);

    /** @throws com.fashion.commerce.shared.error.BusinessException 404/422 as {@link #shipped} */
    void delivered(String consignmentCode);
}
