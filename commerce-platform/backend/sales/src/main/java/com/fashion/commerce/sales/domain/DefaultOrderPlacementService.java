package com.fashion.commerce.sales.domain;

import com.fashion.commerce.billing.api.InvoiceNumberService;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.VariantSummary;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.api.WarehouseDirectory;
import com.fashion.commerce.inventory.api.WarehouseRef;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.sales.persistence.CartRepository;
import com.fashion.commerce.sales.persistence.CustomerOrderRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.outbox.OutboxWriter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.util.*;

/**
 * Cart to order, in one transaction.
 *
 * <p>Placement is deliberately atomic rather than a saga. Everything it touches —
 * stock reservation, order rows, consignments, invoice numbering, the outbox
 * event — lives in the same database, so a transaction gives exactly the
 * all-or-nothing guarantee a saga would have to reconstruct with compensations.
 * The genuinely distributed steps (payment capture, courier dispatch,
 * notification) run afterwards, driven by the outbox event this writes.
 */
@Service
class DefaultOrderPlacementService implements OrderPlacementService {

    private static final Duration RESERVATION_TTL = Duration.ofHours(2);

    private final CartRepository carts;
    private final CustomerOrderRepository orders;
    private final ProductQueryService products;
    private final InventoryService inventory;
    private final WarehouseDirectory warehouses;
    private final InvoiceNumberService invoiceNumbers;
    private final OutboxWriter outbox;
    private final JdbcTemplate jdbc;

    DefaultOrderPlacementService(CartRepository carts, CustomerOrderRepository orders,
                                 ProductQueryService products, InventoryService inventory,
                                 WarehouseDirectory warehouses, InvoiceNumberService invoiceNumbers,
                                 OutboxWriter outbox, JdbcTemplate jdbc) {
        this.carts = carts;
        this.orders = orders;
        this.products = products;
        this.inventory = inventory;
        this.warehouses = warehouses;
        this.invoiceNumbers = invoiceNumbers;
        this.outbox = outbox;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public OrderView place(PlaceOrderCommand command) {
        Cart cart = carts.findById(command.cartId())
            .orElseThrow(() -> BusinessException.notFound("Cart", command.cartId()));

        if (!"ACTIVE".equals(cart.getStatus())) {
            throw BusinessException.conflict("order.cart_not_active",
                "Cart %s is already %s".formatted(cart.getId(), cart.getStatus()));
        }
        if (cart.getEntries().isEmpty()) {
            throw BusinessException.unprocessable("order.empty_cart", "Cannot place an empty order");
        }
        // A cart invalidated by a mutation has totals that no longer match its
        // lines. Charging that total is the bug this guard exists to prevent.
        if (!cart.isCalculated()) {
            throw BusinessException.unprocessable("order.stale_cart",
                "Cart must be recalculated before it can be placed");
        }

        WarehouseRef origin = "PICKUP".equals(command.fulfilmentType())
            ? choosePickupOrigin(cart, command.pickupWarehouseId())
            : chooseOrigin(cart);
        String stateName = stateNameFor(command.shipStateCode());

        CustomerOrder order = new CustomerOrder(nextOrderNumber(), cart.getStoreId(),
            cart.getCurrency(), "en-IN");
        order.setCustomer(command.customerId(), command.guestEmail(),
            command.customerId() == null ? UUID.randomUUID().toString().replace("-", "") : null);
        order.setShippingAddress(command.recipientName(), command.phone(), command.line1(),
            command.line2(), command.city(), stateName, command.shipStateCode(),
            command.postalCode());
        order.setTotals(cart.getSubtotal(), java.math.BigDecimal.ZERO, cart.getTaxTotal(),
            cart.getDeliveryCost(), cart.getGrandTotal());
        order.setPayment(cart.getPaymentMethod() == null ? "PREPAID" : cart.getPaymentMethod(),
            cart.getCodSurcharge());
        order.setSourceCart(cart.getId());
        // Frozen from the cart, not re-resolved from current configuration: the
        // cart's market is what priced these lines, and an order whose market
        // could be recomputed later would stop matching its own totals the first
        // time somebody edited that market.
        order.freezeContext(cart.getWebsiteId(), cart.getMarketId(), cart.getWebsiteMarketId(),
            null, websiteCodeOf(cart.getWebsiteId()), marketCodeOf(cart.getMarketId()));
        order.setFulfilment(command.fulfilmentType(), command.pickupWarehouseId());

        // Wave 2 allocates the whole order to one origin. The consignment layer is
        // already plural, so Wave 4's real sourcing changes this method and nothing
        // downstream of it.
        Consignment consignment = order.addConsignment("CN-" + order.getOrderNumber() + "-1",
            origin.id());

        for (CartEntry line : cart.getEntries()) {
            VariantSummary variant = products.findVariant(line.getVariantId())
                .orElseThrow(() -> BusinessException.notFound("Variant", line.getVariantId()));

            OrderEntry entry = order.addEntry(variant.id(), variant.sku(), variant.productName(),
                line.getQuantity(), line.getBaseUnitPrice(), line.getTaxAmount(), null,
                line.getLineTotal());
            consignment.addEntry(entry, line.getQuantity());
        }

        assignTaxAndInvoice(consignment, origin, command.shipStateCode());

        cart.markOrdered();
        CustomerOrder saved = orders.save(order);

        // Reserved after the order is persisted, so every reservation carries
        // the order's real id and can be found back by it. Previously this ran
        // before the save, when getId() was still null, and had to invent a
        // random reference — which nothing could ever look up. That silently
        // broke every release path keyed on the order: cancelling one released
        // nothing, and the stock stayed held until the TTL sweeper expired it.
        //
        // Ordering is safe because the whole method is one transaction: a line
        // that cannot be reserved throws here and rolls the order back with it,
        // so an unfulfillable order still never exists. It is done as a second
        // pass rather than inline above because ConsignmentEntry references
        // OrderEntry without cascading it — persisting the graph halfway
        // through building it makes Hibernate flush a consignment line whose
        // order line does not exist yet.
        for (OrderEntry entry : saved.getEntries()) {
            boolean reserved = inventory.reserve(entry.getVariantId(), origin.id(),
                entry.getQuantity(),
                new InventoryService.ReservationRef("ORDER", saved.getId()),
                RESERVATION_TTL);
            if (!reserved) {
                throw BusinessException.conflict("order.out_of_stock",
                    "%s is no longer available in the requested quantity".formatted(entry.getSku()));
            }
        }

        // Written in this same transaction. If anything above fails, no consumer
        // ever learns of an order that does not exist.
        outbox.publish("ORDER", saved.getId(), "OrderPlaced", Map.of(
            "orderId", saved.getId().toString(),
            "orderNumber", saved.getOrderNumber(),
            "storeId", saved.getStoreId().toString(),
            "grandTotal", saved.getGrandTotal().toPlainString(),
            "currency", cart.getCurrency()));

        return view(saved, origin);
    }

    /**
     * Determines the tax position and issues the invoice for this parcel.
     *
     * <p>Origin state versus destination state is the whole determination: goods
     * that stay within a state attract CGST+SGST, goods that cross attract IGST.
     * The invoice is then numbered against the origin's registration, which is why
     * a two-origin order cannot share one invoice series.
     */
    private void assignTaxAndInvoice(Consignment consignment, WarehouseRef origin,
                                     String destinationStateCode) {
        if (origin.stateCode() == null || origin.gstRegistrationId() == null) {
            // Configuration gap rather than a customer problem — but an order that
            // cannot be invoiced must not be accepted silently.
            throw BusinessException.unprocessable("order.origin_not_registered",
                "Warehouse %s has no GST registration; it cannot dispatch orders"
                    .formatted(origin.code()));
        }
        consignment.assignTax(origin.gstRegistrationId(), origin.stateCode(), destinationStateCode);
        consignment.assignInvoice(
            invoiceNumbers.allocate(origin.gstRegistrationId(), LocalDate.now()));
    }

    private WarehouseRef chooseOrigin(Cart cart) {
        return warehouses.sourcingCandidates(cart.getStoreId()).stream().findFirst()
            .orElseThrow(() -> BusinessException.unprocessable("order.no_origin",
                "No fulfilment location is available for this store"));
    }

    /** A pickup order reserves its selected retail location, never a DC chosen by priority. */
    private WarehouseRef choosePickupOrigin(Cart cart, UUID pickupWarehouseId) {
        WarehouseRef pickup = warehouses.byId(pickupWarehouseId)
            .filter(WarehouseRef::pickupEnabled)
            .orElseThrow(() -> BusinessException.unprocessable("order.invalid_pickup_location",
                "The selected location is not enabled for pickup"));

        for (CartEntry line : cart.getEntries()) {
            boolean canCollect = inventory.collectionPointsFor(line.getVariantId(), cart.getStoreId(), null, null)
                .stream().anyMatch(point -> point.warehouseId().equals(pickupWarehouseId)
                    && point.available() >= line.getQuantity());
            if (!canCollect) {
                throw BusinessException.conflict("order.pickup_out_of_stock",
                    "The selected pickup location cannot fulfil this cart");
            }
        }
        return pickup;
    }

    /** Codes captured at placement so an order stays readable if the market is renamed. */
    private String marketCodeOf(UUID marketId) {
        if (marketId == null) return null;
        return jdbc.query("SELECT code FROM market WHERE id = ?",
            (rs, n) -> rs.getString(1), marketId).stream().findFirst().orElse(null);
    }

    private String websiteCodeOf(UUID websiteId) {
        if (websiteId == null) return null;
        return jdbc.query("SELECT code FROM website WHERE id = ?",
            (rs, n) -> rs.getString(1), websiteId).stream().findFirst().orElse(null);
    }

    private String nextOrderNumber() {
        Long n = jdbc.queryForObject("SELECT nextval('order_number_seq')", Long.class);
        return "ORD-%d".formatted(n);
    }

    /** Resolves the printed state name, and rejects a code that is not a real GST state. */
    private String stateNameFor(String stateCode) {
        List<String> names = jdbc.queryForList(
            "SELECT name FROM indian_state WHERE code = ? AND active", String.class, stateCode);

        if (names.isEmpty()) {
            throw BusinessException.unprocessable("order.unknown_state",
                "%s is not an active GST state code".formatted(stateCode));
        }
        return names.getFirst();
    }

    private OrderView view(CustomerOrder order, WarehouseRef origin) {
        List<OrderView.ConsignmentView> consignments = order.getConsignments().stream()
            .map(c -> new OrderView.ConsignmentView(c.getId(), c.getCode(), c.getWarehouseId(),
                origin.stateCode(), c.getPlaceOfSupplyState(), c.getTaxTreatment(),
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

        return new OrderView(order.getId(), order.getOrderNumber(), order.getStatus(),
            order.getSubtotal(), order.getDiscountTotal(), order.getTaxTotal(),
            order.getDeliveryCost(), order.getCodSurcharge(), order.getGrandTotal(),
            order.getPaymentMethod(), order.getPlacedAt(), shipping,
            order.getFulfilmentType(), order.getPickupWarehouseId(),
            order.getGuestLookupToken(), lines, consignments);
    }
}
