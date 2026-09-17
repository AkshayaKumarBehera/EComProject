package com.fashion.commerce.sales.api;

import java.util.List;
import java.util.UUID;

/**
 * The return lifecycle, from request to refund.
 *
 * <p>Split into steps that mirror what physically happens — approved, collected,
 * received, inspected, refunded — because money moves at the end and each step
 * is a different person on a different day. A single "process return" call would
 * refund goods nobody has looked at.
 */
public interface ReturnService {

    /** Raised by the customer. Checks eligibility before anything is created. */
    ReturnView request(ReturnCommands.Request request, UUID customerId);

    ReturnView approve(String returnCode);

    ReturnView reject(String returnCode, String why);

    /** The customer's own cancellation, before the goods are collected. */
    ReturnView cancel(String returnCode, UUID customerId);

    ReturnView schedulePickup(String returnCode, String carrier, String trackingId);

    ReturnView markInTransit(String returnCode);

    ReturnView markReceived(String returnCode);

    /** Records a return handed in at a retail inventory location. */
    ReturnView markReceived(String returnCode, UUID receivedWarehouseId);

    /** Records what the warehouse found, line by line. */
    ReturnView inspect(String returnCode, List<ReturnCommands.Inspection> results,
                       String inspector, String note);

    /**
     * Issues the credit note, moves the money and restocks what passed.
     *
     * <p>All three in one transaction. A refund without a credit note leaves GST
     * paid and unrecovered; a credit note without a refund tells the tax
     * authority money went back when it did not.
     */
    ReturnView refund(String returnCode);

    ReturnView byCode(String returnCode);

    List<ReturnView> forCustomer(UUID customerId);

    /** Every return in the store, newest first — the back office's triage queue. */
    AdminReturnPage findAll(int page, int size);

    /** Received but not yet inspected — the warehouse's own work queue. */
    long countAwaitingInspection();

    record AdminReturnSummary(UUID id, String code, String orderNumber, String status,
                              UUID customerId, java.time.Instant createdAt) {}

    /** A page of {@link AdminReturnSummary}, spelled out rather than a library type the web layer would have to import. */
    record AdminReturnPage(List<AdminReturnSummary> items, long totalCount, int page, int size) {}
}
