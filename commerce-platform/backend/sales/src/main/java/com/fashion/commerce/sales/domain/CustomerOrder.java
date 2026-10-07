package com.fashion.commerce.sales.domain;

import com.fashion.commerce.sales.api.BillingAddress;
import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/**
 * An order, which is a snapshot rather than a set of references.
 *
 * <p>Product names, prices and addresses are copied in at placement. Deleting a
 * product or repricing it must never alter what a historical invoice says — that
 * is both a customer-trust property and, for the GST fields, a statutory one.
 */
@Entity
@Table(name = "customer_order")
public class CustomerOrder extends BaseEntity {

    @Column(name = "order_number", nullable = false, unique = true, length = 30)
    private String orderNumber;

    @Column(name = "store_id", nullable = false)  private UUID storeId;
    @Column(name = "customer_id")                 private UUID customerId;
    @Column(name = "guest_email", length = 254)   private String guestEmail;
    @Column(name = "guest_lookup_token", length = 64) private String guestLookupToken;

    @Column(name = "currency", nullable = false, length = 3)  private String currency;
    @Column(name = "locale",   nullable = false, length = 20) private String locale;

    @Column(name = "status",         nullable = false, length = 30) private String status = "PLACED";
    @Column(name = "payment_status", nullable = false, length = 30) private String paymentStatus = "PENDING";

    @Column(name = "ship_recipient_name", nullable = false, length = 160) private String shipRecipientName;
    @Column(name = "ship_phone",       nullable = false, length = 20)  private String shipPhone;
    @Column(name = "ship_line1",       nullable = false, length = 200) private String shipLine1;
    @Column(name = "ship_line2",       length = 200)                   private String shipLine2;
    @Column(name = "ship_city",        nullable = false, length = 80)  private String shipCity;
    @Column(name = "ship_state",       nullable = false, length = 80)  private String shipState;
    @Column(name = "ship_state_code",  length = 2)                     private String shipStateCode;
    @Column(name = "ship_postal_code", nullable = false, length = 10)  private String shipPostalCode;
    @Column(name = "ship_country",     nullable = false, length = 2)   private String shipCountry = "IN";

    // Billing address snapshot: all columns set or none (ck_order_billing_all_or_nothing).
    @Column(name = "bill_recipient_name", length = 160) private String billRecipientName;
    @Column(name = "bill_phone",          length = 20)  private String billPhone;
    @Column(name = "bill_line1",          length = 200) private String billLine1;
    @Column(name = "bill_line2",          length = 200) private String billLine2;
    @Column(name = "bill_city",           length = 80)  private String billCity;
    @Column(name = "bill_state",          length = 80)  private String billState;
    @Column(name = "bill_postal_code",    length = 10)  private String billPostalCode;
    @Column(name = "bill_country",        length = 2)   private String billCountry;

    @Column(name = "delivery_mode_code", nullable = false, length = 60)
    private String deliveryModeCode = "standard";

    @Column(name = "fulfilment_type", nullable = false, length = 20)
    private String fulfilmentType = "DELIVERY";

    @Column(name = "pickup_warehouse_id") private UUID pickupWarehouseId;

    /**
     * The commercial context as it stood when the order was placed.
     *
     * <p>Frozen. Never recomputed from current website configuration: an order's
     * market decided its prices, its tax and its delivery options, and deriving
     * it later from a configuration that has since changed would rewrite history
     * — a year-old invoice would stop matching the order beside it.
     *
     * <p>The codes are stored alongside the ids on purpose. An id answers "which
     * row"; a code answers "which market" to a human reading the order later, and
     * survives the market being archived or renamed.
     */
    @Column(name = "website_id")        private UUID websiteId;
    @Column(name = "market_id")         private UUID marketId;
    @Column(name = "website_market_id") private UUID websiteMarketId;
    @Column(name = "channel_id")        private UUID channelId;
    @Column(name = "market_code", length = 60)  private String marketCode;
    @Column(name = "website_code", length = 60) private String websiteCode;

    @Column(name = "subtotal",       nullable = false) private BigDecimal subtotal;
    @Column(name = "discount_total", nullable = false) private BigDecimal discountTotal = BigDecimal.ZERO;
    @Column(name = "tax_total",      nullable = false) private BigDecimal taxTotal = BigDecimal.ZERO;
    @Column(name = "delivery_cost",  nullable = false) private BigDecimal deliveryCost = BigDecimal.ZERO;
    @Column(name = "grand_total",    nullable = false) private BigDecimal grandTotal;

    @Column(name = "payment_method", nullable = false, length = 20) private String paymentMethod = "PREPAID";
    @Column(name = "cod_surcharge",  nullable = false) private BigDecimal codSurcharge = BigDecimal.ZERO;

    @Column(name = "source_cart_id") private UUID sourceCartId;
    @Column(name = "placed_at", nullable = false) private Instant placedAt = Instant.now();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<OrderEntry> entries = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Consignment> consignments = new ArrayList<>();

    protected CustomerOrder() {}

    CustomerOrder(String orderNumber, UUID storeId, String currency, String locale) {
        this.orderNumber = orderNumber;
        this.storeId = storeId;
        this.currency = currency;
        this.locale = locale;
    }

    public String getOrderNumber() { return orderNumber; }

    /** The currency every total on this order is denominated in. */
    public String getCurrency() { return currency; }
    public UUID getStoreId() { return storeId; }
    public String getStatus() { return status; }
    public String getFulfilmentType() { return fulfilmentType; }
    public UUID getPickupWarehouseId() { return pickupWarehouseId; }
    public UUID getWebsiteId() { return websiteId; }
    public UUID getMarketId() { return marketId; }
    public UUID getWebsiteMarketId() { return websiteMarketId; }
    public UUID getChannelId() { return channelId; }
    public String getMarketCode() { return marketCode; }
    public String getWebsiteCode() { return websiteCode; }

    /**
     * Copies the cart's context onto the order, once.
     *
     * <p>Package-private and write-once by convention: nothing outside placement
     * should ever change an order's market, because the money has already been
     * calculated against it.
     */
    void freezeContext(UUID websiteId, UUID marketId, UUID websiteMarketId, UUID channelId,
                       String websiteCode, String marketCode) {
        this.websiteId = websiteId;
        this.marketId = marketId;
        this.websiteMarketId = websiteMarketId;
        this.channelId = channelId;
        this.websiteCode = websiteCode;
        this.marketCode = marketCode;
    }

    /**
     * Called only after {@code FulfilmentProcessService.signal} has already
     * accepted a CANCELLED transition — that call is what enforces the real
     * business rule (no cancelling once picked), so this is just recording the
     * outcome, not re-deciding whether it was allowed.
     */
    public void cancel() { this.status = "CANCELLED"; }
    public String getShipStateCode() { return shipStateCode; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getDiscountTotal() { return discountTotal; }
    public BigDecimal getTaxTotal() { return taxTotal; }
    public BigDecimal getGrandTotal() { return grandTotal; }
    public String getShipRecipientName() { return shipRecipientName; }
    public String getShipPhone() { return shipPhone; }
    public String getShipLine1() { return shipLine1; }
    public String getShipLine2() { return shipLine2; }
    public String getShipCity() { return shipCity; }
    public String getShipState() { return shipState; }
    public String getShipPostalCode() { return shipPostalCode; }
    public String getGuestLookupToken() { return guestLookupToken; }
    public UUID getCustomerId() { return customerId; }
    public String getGuestEmail() { return guestEmail; }
    public java.time.Instant getPlacedAt() { return placedAt; }
    public List<OrderEntry> getEntries() { return Collections.unmodifiableList(entries); }
    public List<Consignment> getConsignments() { return Collections.unmodifiableList(consignments); }

    void setCustomer(UUID customerId, String guestEmail, String guestLookupToken) {
        this.customerId = customerId;
        this.guestEmail = guestEmail;
        this.guestLookupToken = guestLookupToken;
    }

    void setShippingAddress(String recipientName, String phone, String line1, String line2,
                            String city, String stateName, String stateCode, String postalCode) {
        this.shipRecipientName = recipientName;
        this.shipPhone = phone;
        this.shipLine1 = line1;
        this.shipLine2 = line2;
        this.shipCity = city;
        this.shipState = stateName;
        this.shipStateCode = stateCode;
        this.shipPostalCode = postalCode;
    }

    void setBillingAddress(BillingAddress billing) {
        this.billRecipientName = billing.recipientName();
        this.billPhone = billing.phone();
        this.billLine1 = billing.line1();
        this.billLine2 = billing.line2();
        this.billCity = billing.city();
        this.billState = billing.state();
        this.billPostalCode = billing.postalCode();
        this.billCountry = billing.country();
    }

    /** Null when the order was placed without one. */
    public BillingAddress getBillingAddress() {
        if (billLine1 == null) return null;
        return new BillingAddress(billRecipientName, billPhone, billLine1, billLine2, billCity,
            billState, billPostalCode, billCountry);
    }

    void setShippingAddress(String recipientName, String phone, String line1, String line2,
                            String city, String stateName, String stateCode, String postalCode,
                            String country) {
        setShippingAddress(recipientName, phone, line1, line2, city, stateName, stateCode,
            postalCode);
        this.shipCountry = country;
    }

    void setTotals(BigDecimal subtotal, BigDecimal discountTotal,
                   BigDecimal taxTotal, BigDecimal deliveryCost, BigDecimal grandTotal) {
        this.subtotal = subtotal;
        this.discountTotal = discountTotal;
        this.taxTotal = taxTotal;
        this.deliveryCost = deliveryCost;
        this.grandTotal = grandTotal;
    }

    void setSourceCart(UUID cartId) { this.sourceCartId = cartId; }

    void setFulfilment(String fulfilmentType, UUID pickupWarehouseId) {
        this.fulfilmentType = fulfilmentType;
        this.pickupWarehouseId = pickupWarehouseId;
    }

    void setPayment(String paymentMethod, BigDecimal codSurcharge) {
        this.paymentMethod = paymentMethod;
        this.codSurcharge = codSurcharge;
    }

    public String getPaymentMethod() { return paymentMethod; }
    public BigDecimal getCodSurcharge() { return codSurcharge; }
    public BigDecimal getDeliveryCost() { return deliveryCost; }

    OrderEntry addEntry(UUID variantId, String sku, String productName, int quantity,
                        BigDecimal unitPrice, BigDecimal taxAmount, BigDecimal taxRate,
                        BigDecimal lineTotal, BigDecimal listPrice, BigDecimal effectiveUnitPrice,
                        String priceSource, UUID priceListId, UUID priceEntryId,
                        Instant priceCalculatedAt) {
        OrderEntry entry = new OrderEntry(this, variantId, sku, productName, quantity,
            unitPrice, taxAmount, taxRate, lineTotal, listPrice, effectiveUnitPrice,
            priceSource, priceListId, priceEntryId, priceCalculatedAt, entries.size() * 10);
        entries.add(entry);
        return entry;
    }

    Consignment addConsignment(String code, UUID warehouseId) {
        Consignment consignment = new Consignment(this, code, warehouseId);
        consignments.add(consignment);
        return consignment;
    }
}
