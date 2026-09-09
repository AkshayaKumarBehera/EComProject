package com.fashion.commerce.sales.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What goes back to the customer.
 *
 * <p>Every figure is derived from what was actually charged on the order, never
 * recomputed from today's prices or today's tax rates. A price drop or a rate
 * change between the sale and the return is ordinary, and refunding today's
 * number would either short the customer or hand back more than was taken —
 * and would leave the credit note disagreeing with the invoice it reverses.
 */
final class RefundCalculator {

    record LineRefund(UUID orderEntryId, BigDecimal gross, BigDecimal tax) {}

    record Result(List<LineRefund> lines, BigDecimal goodsTotal,
                  BigDecimal deliveryRefund, BigDecimal total,
                  BigDecimal taxableValue, BigDecimal taxAmount) {}

    private RefundCalculator() {}

    /**
     * @param wholeOrder whether every unit on the order is now being returned,
     *                   which is the only case where delivery goes back
     */
    static Result compute(Map<UUID, OrderEntry> orderEntries,
                          List<ReturnEntry> returnLines,
                          BigDecimal deliveryCost,
                          boolean wholeOrder) {

        List<LineRefund> refunds = returnLines.stream().map(line -> {
            OrderEntry ordered = orderEntries.get(line.getOrderEntryId());

            // Proportional to units, not a fresh multiplication of unit price:
            // the line total already carries its share of any discount, and
            // recomputing would quietly refund the pre-discount amount.
            BigDecimal share = BigDecimal.valueOf(line.getQuantity())
                .divide(BigDecimal.valueOf(ordered.getQuantity()), 10, RoundingMode.HALF_UP);

            BigDecimal gross = ordered.getLineTotal().multiply(share)
                .setScale(2, RoundingMode.HALF_UP);
            BigDecimal tax = ordered.getTaxAmount().multiply(share)
                .setScale(2, RoundingMode.HALF_UP);

            return new LineRefund(line.getOrderEntryId(), gross, tax);
        }).toList();

        BigDecimal goods = refunds.stream().map(LineRefund::gross)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal tax = refunds.stream().map(LineRefund::tax)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Delivery is a service that was performed. It goes back only when the
        // whole order does — a customer keeping one of three items has still had
        // the parcel delivered, and refunding shipping per line would pay it out
        // several times over.
        BigDecimal delivery = wholeOrder ? deliveryCost : BigDecimal.ZERO;

        // The COD surcharge is deliberately never refunded: it paid for cash
        // collection, and that happened.
        BigDecimal total = goods.add(delivery);

        return new Result(refunds, goods, delivery, total, goods.subtract(tax), tax);
    }
}
