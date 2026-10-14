package com.fashion.commerce.sales.domain;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.inventory.api.WarehouseDirectory;
import com.fashion.commerce.sales.api.OrderQueryService;
import com.fashion.commerce.sales.api.OrderView;
import com.fashion.commerce.sales.persistence.CustomerOrderQueryRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultOrderQueryService implements OrderQueryService {

    private final CustomerOrderQueryRepository orders;
    private final WarehouseDirectory warehouses;
    private final ProductQueryService products;

    DefaultOrderQueryService(CustomerOrderQueryRepository orders, WarehouseDirectory warehouses,
                             ProductQueryService products) {
        this.orders = orders;
        this.warehouses = warehouses;
        this.products = products;
    }

    @Override
    @Transactional(readOnly = true)
    public OrderView byNumberForCustomer(String orderNumber, UUID customerId) {
        return view(orders.findByOrderNumberAndCustomerId(orderNumber, customerId)
            .orElseThrow(() -> BusinessException.notFound("Order", orderNumber)));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderView byNumberForGuest(String orderNumber, String lookupToken) {
        return view(orders.findByOrderNumberAndGuestLookupToken(orderNumber, lookupToken)
            .orElseThrow(() -> BusinessException.notFound("Order", orderNumber)));
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<OrderView> byNumberForAdmin(String orderNumber) {
        return orders.findByOrderNumber(orderNumber).map(this::view);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderSummary> historyFor(UUID customerId) {
        return orders.findByCustomerIdOrderByPlacedAtDesc(customerId).stream()
            .map(o -> new OrderSummary(o.getId(), o.getOrderNumber(), o.getStatus(),
                o.getGrandTotal(), o.getCurrency(), o.getPlacedAt()))
            .toList();
    }

    private OrderView view(CustomerOrder order) {
        List<OrderView.ConsignmentView> consignments = order.getConsignments().stream()
            .map(c -> new OrderView.ConsignmentView(c.getId(), c.getCode(), c.getWarehouseId(),
                warehouses.byId(c.getWarehouseId())
                    .map(w -> w.stateCode()).orElse(null),
                c.getPlaceOfSupplyState(), c.getTaxTreatment(),
                c.getInvoiceNumber(), c.getStatus(),
                c.getCarrier(), c.getTrackingId(), c.getShippedAt(), c.getDeliveredAt()))
            .toList();

        List<OrderView.OrderLineView> lines = order.getEntries().stream()
            .map(e -> new OrderView.OrderLineView(e.getSku(), e.getProductName(),
                e.getVariantId() == null ? null : products.primaryImageUrl(e.getVariantId()).orElse(null),
                e.getQuantity(), e.getBaseUnitPrice(), e.getDiscountAmount(),
                e.getTaxAmount(), e.getLineTotal()))
            .toList();

        OrderView.ShippingAddress shipping = new OrderView.ShippingAddress(
            order.getShipRecipientName(), order.getShipPhone(), order.getShipLine1(),
            order.getShipLine2(), order.getShipCity(), order.getShipState(), order.getShipPostalCode());

        // Deliberately null on read: the token was handed over once at placement.
        return new OrderView(order.getId(), order.getOrderNumber(), order.getStatus(),
            order.getSubtotal(), order.getDiscountTotal(), order.getTaxTotal(),
            order.getDeliveryCost(), order.getCodSurcharge(), order.getGrandTotal(),
            order.getCurrency(),
            order.getPaymentMethod(), order.getPlacedAt(), shipping,
            order.getFulfilmentType(), order.getPickupWarehouseId(), null, lines, consignments,
            order.getBillingAddress());
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<UUID> deliveredPurchaseOf(UUID customerId, UUID productId) {
        return orders.deliveredPurchaseOf(customerId, productId);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminOrderPage findAll(int page, int size) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "placedAt"));
        var result = orders.findAll(pageable);
        List<AdminOrderSummary> items = result.getContent().stream()
            .map(o -> new AdminOrderSummary(o.getId(), o.getOrderNumber(), o.getStatus(),
                o.getCustomerId(), o.getGuestEmail(), o.getGrandTotal(), o.getCurrency(),
                o.getPlacedAt()))
            .toList();
        return new AdminOrderPage(items, result.getTotalElements(), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderStats statsSince(java.time.Instant since) {
        List<Object[]> rows = orders.orderStatsSince(since);
        long count = rows.stream().mapToLong(r -> ((Number) r[1]).longValue()).sum();
        List<CurrencyRevenue> revenue = rows.stream()
            .map(r -> new CurrencyRevenue((String) r[0], (java.math.BigDecimal) r[2]))
            .toList();
        // The count sums across currencies because an order is an order; the
        // money does not, because money in different currencies is not one sum.
        return new OrderStats(count, revenue);
    }

    @Override
    @Transactional(readOnly = true)
    public long countAwaitingFulfilment() {
        return orders.countAwaitingFulfilment();
    }

    @Override
    @Transactional(readOnly = true)
    public SalesReport salesReport(java.time.Instant from, java.time.Instant to) {
        List<DailySales> days = orders.dailySales(from, to).stream()
            .map(row -> new DailySales(((java.sql.Timestamp) row[0]).toLocalDateTime().toLocalDate(),
                ((Number) row[1]).longValue(), (java.math.BigDecimal) row[2]))
            .toList();
        long totalOrders = days.stream().mapToLong(DailySales::orderCount).sum();
        java.math.BigDecimal totalRevenue = days.stream().map(DailySales::revenue)
            .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        return new SalesReport(days, totalOrders, totalRevenue);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BestSeller> bestSellers(java.time.Instant from, java.time.Instant to, int limit) {
        return orders.bestSellers(from, to, Math.min(limit <= 0 ? 20 : limit, 200)).stream()
            .map(row -> new BestSeller((String) row[0], (String) row[1],
                ((Number) row[2]).longValue(), (java.math.BigDecimal) row[3]))
            .toList();
    }
}
