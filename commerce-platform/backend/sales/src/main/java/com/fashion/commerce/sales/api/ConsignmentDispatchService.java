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
}
