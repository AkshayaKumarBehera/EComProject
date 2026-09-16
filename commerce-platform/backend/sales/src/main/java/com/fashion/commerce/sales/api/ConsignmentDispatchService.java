package com.fashion.commerce.sales.api;

/**
 * Dispatches one consignment through whichever fulfilment source its
 * warehouse belongs to, and records what happened on the parcel.
 *
 * <p>The order layer's single entry point for "send this". Which of the three
 * sources handles it is resolved here from the warehouse, never chosen by the
 * caller — an operator dispatches a parcel, they do not pick a 3PL.
 */
public interface ConsignmentDispatchService {

    record DispatchCommand(String orderNumber, String consignmentCode,
                           String carrier, String trackingId) {}

    record DispatchView(String consignmentCode, String status, String fulfilmentMode,
                        String partnerCode, String partnerReference,
                        String carrier, String trackingId) {}

    /**
     * @throws com.fashion.commerce.shared.error.BusinessException 404 if the
     *         order or consignment does not exist; 409 if the consignment has
     *         already been dispatched; 422 if the source refused it or its
     *         partner is inactive.
     */
    DispatchView dispatch(DispatchCommand command);

    /**
     * Asks the source to pick and pack without releasing — the first half of a
     * two-phase dispatch, SAP's {@code prepareConsignment}. {@link #dispatch}
     * then releases it.
     *
     * <p>Only a 3PL supports this; see {@code FulfilmentDispatcher
     * .supportsTwoPhaseDispatch} for why it is not real for the other two.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 422 if this
     *         parcel's source dispatches in a single step
     */
    DispatchView prepare(String orderNumber, String consignmentCode);

    /**
     * Points an unsourced parcel at a warehouse so it can be dispatched.
     *
     * <p>Only a back order is unsourced: it is created when a warehouse short
     * -ships, carrying units the customer is still owed but that nobody has
     * found stock for yet. Re-sourcing is a human decision — the original
     * warehouse just proved it cannot fill them — so it is an explicit
     * operation rather than an automatic re-run of the sourcing tiers.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 409 if the
     *         parcel already has a warehouse, 404 if either does not exist
     */
    DispatchView source(String orderNumber, String consignmentCode, String warehouseCode);
}
