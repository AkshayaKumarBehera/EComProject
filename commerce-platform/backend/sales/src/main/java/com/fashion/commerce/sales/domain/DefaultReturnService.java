package com.fashion.commerce.sales.domain;

import com.fashion.commerce.billing.api.CreditNoteCommand;
import com.fashion.commerce.billing.api.CreditNoteService;
import com.fashion.commerce.billing.api.CreditNoteView;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.VariantSummary;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.api.WarehouseDirectory;
import com.fashion.commerce.payment.api.PaymentService;
import com.fashion.commerce.payment.api.PaymentView;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.sales.persistence.CustomerOrderRepository;
import com.fashion.commerce.sales.persistence.ReturnRequestRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
class DefaultReturnService implements ReturnService {

    private final ReturnRequestRepository returns;
    private final CustomerOrderRepository orders;
    private final ProductQueryService products;
    private final InventoryService inventory;
    private final WarehouseDirectory warehouses;
    private final PaymentService payments;
    private final CreditNoteService creditNotes;
    private final ReturnPolicy policy;
    private final OutboxWriter outbox;

    DefaultReturnService(ReturnRequestRepository returns, CustomerOrderRepository orders,
                         ProductQueryService products, InventoryService inventory,
                         WarehouseDirectory warehouses,
                         PaymentService payments, CreditNoteService creditNotes,
                         ReturnPolicy policy, OutboxWriter outbox) {
        this.returns = returns;
        this.orders = orders;
        this.products = products;
        this.inventory = inventory;
        this.warehouses = warehouses;
        this.payments = payments;
        this.creditNotes = creditNotes;
        this.policy = policy;
        this.outbox = outbox;
    }

    // ------------------------------------------------------------- requesting

    @Override
    @Transactional
    public ReturnView request(ReturnCommands.Request request, UUID customerId) {
        CustomerOrder order = orders.findByOrderNumber(request.orderNumber())
            .orElseThrow(() -> BusinessException.notFound("Order", request.orderNumber()));

        if (request.lines() == null || request.lines().isEmpty()) {
            throw BusinessException.unprocessable("return.no_lines",
                "Choose at least one item to return");
        }

        Consignment delivered = deliveredConsignment(order);
        checkWindow(order, delivered);
        checkDestination(order, request.refundDestination());

        Map<UUID, OrderEntry> byId = order.getEntries().stream()
            .collect(Collectors.toMap(OrderEntry::getId, Function.identity()));
        Map<UUID, Integer> alreadyReturned = alreadyReturned(order.getId());

        ReturnRequest returnRequest = new ReturnRequest(order.getId(), customerId,
            nextCode(order.getOrderNumber()), request.reason(), request.comment(),
            request.refundDestination(), delivered.getDeliveredAt());

        for (ReturnCommands.Line line : request.lines()) {
            OrderEntry ordered = byId.get(line.orderEntryId());
            if (ordered == null) {
                throw BusinessException.unprocessable("return.unknown_line",
                    "That item is not on this order");
            }
            if (line.quantity() < 1) {
                throw BusinessException.unprocessable("return.invalid_quantity",
                    "A return must be for at least one unit");
            }
            checkReturnable(ordered);

            int remaining = ordered.getQuantity()
                          - alreadyReturned.getOrDefault(ordered.getId(), 0);
            if (line.quantity() > remaining) {
                // Counts returns already in flight, not just settled ones: a
                // customer with two of three already on a courier's van must not
                // be able to raise a third return for two more.
                throw BusinessException.unprocessable("return.exceeds_purchased",
                    "Only %d of %s can still be returned".formatted(remaining, ordered.getSku()));
            }
            returnRequest.addEntry(new ReturnEntry(ordered.getId(), line.quantity()));
        }

        ReturnRequest saved = returns.save(returnRequest);
        publish(saved, order, "ReturnRequested");
        return view(saved, order);
    }

    // -------------------------------------------------------------- lifecycle

    @Override
    @Transactional
    public ReturnView approve(String returnCode) {
        return transition(returnCode, ReturnRequest::approve, "ReturnApproved");
    }

    @Override
    @Transactional
    public ReturnView reject(String returnCode, String why) {
        return transition(returnCode, r -> r.reject(why), "ReturnRejected");
    }

    @Override
    @Transactional
    public ReturnView cancel(String returnCode, UUID customerId) {
        ReturnRequest request = require(returnCode);
        // Ownership, not just authentication: a return code is guessable enough
        // that "signed in" is not the same as "this is yours".
        if (request.getCustomerId() != null && !request.getCustomerId().equals(customerId)) {
            throw BusinessException.notFound("Return", returnCode);
        }
        return transition(returnCode, ReturnRequest::cancel, "ReturnCancelled");
    }

    @Override
    @Transactional
    public ReturnView schedulePickup(String returnCode, String carrier, String trackingId) {
        return transition(returnCode,
            r -> r.schedulePickup(carrier, trackingId, Instant.now()), "ReturnPickupScheduled");
    }

    @Override
    @Transactional
    public ReturnView markInTransit(String returnCode) {
        return transition(returnCode, ReturnRequest::markInTransit, "ReturnInTransit");
    }

    @Override
    @Transactional
    public ReturnView markReceived(String returnCode) {
        return markReceived(returnCode, null);
    }

    // Annotated in its own right, not left to inherit a caller's transaction:
    // the one-arg overload reaches this by self-invocation, which bypasses the
    // proxy entirely. Without it, a caller with no ambient transaction would
    // load a detached ReturnRequest, lose the markReceived mutation on flush,
    // and still publish ReturnReceived for a return that was never received.
    @Override
    @Transactional
    public ReturnView markReceived(String returnCode, UUID receivedWarehouseId) {
        if (receivedWarehouseId != null) {
            warehouses.byId(receivedWarehouseId)
                .filter(location -> "RETAIL_STORE".equals(location.type()))
                .orElseThrow(() -> BusinessException.unprocessable("return.invalid_store_location",
                    "Returns accepted in store must be received at a retail inventory location"));
        }
        return transition(returnCode, r -> r.markReceived(Instant.now(), receivedWarehouseId),
            "ReturnReceived");
    }

    @Override
    @Transactional
    public ReturnView inspect(String returnCode, List<ReturnCommands.Inspection> results,
                              String inspector, String note) {
        ReturnRequest request = require(returnCode);
        Map<UUID, ReturnEntry> byId = request.getEntries().stream()
            .collect(Collectors.toMap(ReturnEntry::getId, Function.identity()));

        for (ReturnCommands.Inspection result : results) {
            ReturnEntry entry = byId.get(result.returnEntryId());
            if (entry == null) {
                throw BusinessException.unprocessable("return.unknown_entry",
                    "That line is not part of this return");
            }
            entry.inspect(result.passed(), result.note());
        }

        // Every line must be looked at. An uninspected line silently counts as
        // failed, which would quietly withhold a refund nobody decided to withhold.
        if (request.getEntries().stream().anyMatch(e -> e.getQcOutcome() == null)) {
            throw BusinessException.unprocessable("return.incomplete_inspection",
                "Every line must be inspected before the return can be settled");
        }

        request.recordQc(inspector, note);
        publish(request, orderOf(request), "ReturnInspected");
        return view(request, orderOf(request));
    }

    // ----------------------------------------------------------------- refund

    @Override
    @Transactional
    public ReturnView refund(String returnCode) {
        ReturnRequest request = require(returnCode);
        request.ensureRefundable();

        CustomerOrder order = orderOf(request);
        Consignment consignment = deliveredConsignment(order);

        Map<UUID, OrderEntry> byId = order.getEntries().stream()
            .collect(Collectors.toMap(OrderEntry::getId, Function.identity()));

        // Only lines fit to resell are refunded. A worn dress that failed
        // inspection is returned to the customer, not paid for.
        List<ReturnEntry> payable = request.restockable();
        if (payable.isEmpty()) {
            throw BusinessException.unprocessable("return.nothing_to_refund",
                "No line passed inspection, so there is nothing to refund");
        }

        RefundCalculator.Result amounts = RefundCalculator.compute(
            byId, payable, deliveryCost(order), isWholeOrder(order, request, payable));

        amounts.lines().forEach(line -> payable.stream()
            .filter(entry -> entry.getOrderEntryId().equals(line.orderEntryId()))
            .findFirst().ifPresent(entry -> entry.setRefundAmount(line.gross())));

        // The credit note first. If it cannot be issued the money must not move,
        // because a refund without one leaves GST paid and never recovered.
        CreditNoteView note = creditNotes.issue(new CreditNoteCommand(
            request.getId(), consignment.getId(), consignment.getGstRegistrationId(),
            consignment.getInvoiceNumber(), consignment.getPlaceOfSupplyState(),
            consignment.getTaxTreatment(), amounts.taxableValue(), amounts.taxAmount()));

        UUID refundEntryId = moveMoney(request, order, amounts.total());
        restock(request, consignment, byId);

        request.markRefunded(refundEntryId, note.noteNumber(), amounts.total());
        publish(request, order, "ReturnRefunded");
        return view(request, order);
    }

    /**
     * Sends the money back the way it came, where there is a way.
     *
     * <p>A cash-on-delivery order has no authorisation to reverse, so there is
     * nothing for the gateway to do — the amount is settled out of band and the
     * reference recorded. Pretending otherwise would call refund on a transaction
     * that never captured anything.
     */
    private UUID moveMoney(ReturnRequest request, CustomerOrder order, BigDecimal total) {
        if (!"ORIGINAL_INSTRUMENT".equals(request.getRefundDestination())) return null;

        PaymentView payment = payments.forOrder(order.getId())
            .orElseThrow(() -> BusinessException.unprocessable("return.no_payment",
                "No payment was taken for this order, so there is nothing to refund"));

        // The ledger entry, not the transaction: a transaction accumulates
        // several refunds, and a return has to reference the one movement that
        // settled it.
        return payments.refundAndRecord(payment.transactionId(), total).entryId();
    }

    private void restock(ReturnRequest request, Consignment consignment,
                         Map<UUID, OrderEntry> byId) {
        for (ReturnEntry entry : request.restockable()) {
            OrderEntry ordered = byId.get(entry.getOrderEntryId());
            if (ordered.getVariantId() == null) continue;   // product deleted since

            UUID restockLocation = request.getReceivedWarehouseId() == null
                ? consignment.getWarehouseId() : request.getReceivedWarehouseId();
            inventory.receive(ordered.getVariantId(), restockLocation,
                entry.getQuantity());
            entry.markRestocked();
        }
    }

    // ------------------------------------------------------------ eligibility

    private Consignment deliveredConsignment(CustomerOrder order) {
        return order.getConsignments().stream()
            .filter(c -> c.getDeliveredAt() != null)
            .findFirst()
            .orElseThrow(() -> BusinessException.unprocessable("return.not_delivered",
                "This order has not been delivered yet"));
    }

    private void checkWindow(CustomerOrder order, Consignment delivered) {
        int days = policy.windowDays(order.getStoreId());
        Instant deadline = delivered.getDeliveredAt().plus(Duration.ofDays(days));
        if (Instant.now().isAfter(deadline)) {
            throw BusinessException.unprocessable("return.window_closed",
                "The %d-day return window for this order has closed".formatted(days));
        }
    }

    private void checkReturnable(OrderEntry entry) {
        if (entry.getVariantId() == null) return;   // product gone; judge it manually
        products.findVariant(entry.getVariantId())
            .map(VariantSummary::productId)
            .filter(productId -> !products.isReturnable(productId))
            .ifPresent(productId -> {
                throw BusinessException.unprocessable("return.not_returnable",
                    "%s cannot be returned".formatted(entry.getProductName()));
            });
    }

    private void checkDestination(CustomerOrder order, String destination) {
        if ("COD".equals(order.getPaymentMethod())
                && "ORIGINAL_INSTRUMENT".equals(destination)) {
            // Caught here rather than at refund time, which is after the goods
            // have been collected and inspected and the customer is waiting.
            throw BusinessException.unprocessable("return.no_instrument",
                "This order was paid in cash, so choose a bank transfer or store credit");
        }
    }

    private Map<UUID, Integer> alreadyReturned(UUID orderId) {
        Map<UUID, Integer> taken = new HashMap<>();
        returns.quantitiesAlreadyReturned(orderId).forEach(row ->
            taken.put((UUID) row[0], ((Number) row[1]).intValue()));
        return taken;
    }

    private boolean isWholeOrder(CustomerOrder order, ReturnRequest request,
                                 List<ReturnEntry> payable) {
        Map<UUID, Integer> returning = alreadyReturned(order.getId());
        return order.getEntries().stream().allMatch(entry ->
            returning.getOrDefault(entry.getId(), 0) >= entry.getQuantity());
    }

    private BigDecimal deliveryCost(CustomerOrder order) {
        // The order's own recorded charge, not a re-quote and not a subtraction
        // of the other totals: the ladder may have moved since, and any discount
        // line would silently distort a derived figure. The customer is owed what
        // the order says they paid.
        return order.getDeliveryCost() == null ? BigDecimal.ZERO : order.getDeliveryCost();
    }

    // ---------------------------------------------------------------- reading

    @Override
    @Transactional(readOnly = true)
    public ReturnView byCode(String returnCode) {
        ReturnRequest request = require(returnCode);
        return view(request, orderOf(request));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReturnView> forCustomer(UUID customerId) {
        return returns.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
            .map(request -> view(request, orderOf(request)))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AdminReturnPage findAll(int page, int size) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        var result = returns.findAll(pageable);
        List<AdminReturnSummary> items = result.getContent().stream()
            .map(r -> new AdminReturnSummary(r.getId(), r.getCode(),
                orderOf(r).getOrderNumber(), r.getStatus(), r.getCustomerId(), r.getCreatedAt()))
            .toList();
        return new AdminReturnPage(items, result.getTotalElements(), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public long countAwaitingInspection() {
        return returns.countByStatus("RECEIVED");
    }

    // ----------------------------------------------------------------- detail

    private ReturnView transition(String returnCode, java.util.function.Consumer<ReturnRequest> step,
                                  String eventType) {
        ReturnRequest request = require(returnCode);
        step.accept(request);
        CustomerOrder order = orderOf(request);
        publish(request, order, eventType);
        return view(request, order);
    }

    private ReturnRequest require(String returnCode) {
        return returns.findByCode(returnCode)
            .orElseThrow(() -> BusinessException.notFound("Return", returnCode));
    }

    private CustomerOrder orderOf(ReturnRequest request) {
        return orders.findById(request.getOrderId())
            .orElseThrow(() -> BusinessException.notFound("Order", request.getOrderId()));
    }

    private String nextCode(String orderNumber) {
        return "RET-" + orderNumber.replace("ORD-", "") + "-"
             + Integer.toHexString((int) (System.nanoTime() & 0xFFFF)).toUpperCase();
    }

    private void publish(ReturnRequest request, CustomerOrder order, String eventType) {
        outbox.publish("RETURN", request.getId(), eventType, Map.of(
            "returnCode", request.getCode(),
            "orderNumber", order.getOrderNumber(),
            "status", request.getStatus()));
    }

    private ReturnView view(ReturnRequest request, CustomerOrder order) {
        Map<UUID, OrderEntry> byId = order.getEntries().stream()
            .collect(Collectors.toMap(OrderEntry::getId, Function.identity()));

        List<ReturnView.Line> lines = request.getEntries().stream().map(entry -> {
            OrderEntry ordered = byId.get(entry.getOrderEntryId());
            return new ReturnView.Line(entry.getId(), entry.getOrderEntryId(),
                ordered == null ? null : ordered.getSku(),
                ordered == null ? null : ordered.getProductName(),
                entry.getQuantity(), entry.getRefundAmount(),
                entry.getQcOutcome(), entry.isRestocked());
        }).toList();

        return new ReturnView(request.getId(), request.getCode(), order.getOrderNumber(),
            request.getStatus(), request.getReason(), request.getRefundDestination(),
            request.getRefundTotal(), order.getCurrency(),
            creditNotes.forReturn(request.getId()).map(CreditNoteView::noteNumber).orElse(null),
            request.getRefundedAt(), lines);
    }
}
