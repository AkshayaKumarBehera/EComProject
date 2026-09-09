package com.fashion.commerce.sales.domain;

import com.fashion.commerce.shared.domain.BaseEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/**
 * A cart, whose totals are always server-computed.
 *
 * <p>Every monetary field here is derived, never accepted from a client. That is
 * the single rule that makes the cart trustworthy: a client that can post a price
 * can post any price, and no amount of validation downstream recovers from it.
 * {@code calculated} is cleared on every mutation so a stale total cannot be
 * checked out by accident.
 */
@Entity
@Table(name = "cart")
public class Cart extends BaseEntity {

    @Column(name = "store_id", nullable = false)   private UUID storeId;
    @Column(name = "customer_id")                  private UUID customerId;
    @Column(name = "guest_token", length = 64)     private String guestToken;
    @Column(name = "guest_email", length = 255)    private String guestEmail;
    @Column(name = "name", length = 255)           private String name;
    @Column(name = "description", length = 255)    private String description;
    @Column(name = "saved_at")                     private Instant savedAt;
    @Column(name = "currency", nullable = false, length = 3)  private String currency;
    @Column(name = "locale",   nullable = false, length = 20) private String locale;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(name = "subtotal",       nullable = false) private BigDecimal subtotal      = BigDecimal.ZERO;
    @Column(name = "discount_total", nullable = false) private BigDecimal discountTotal = BigDecimal.ZERO;
    @Column(name = "tax_total",      nullable = false) private BigDecimal taxTotal      = BigDecimal.ZERO;
    @Column(name = "delivery_cost",  nullable = false) private BigDecimal deliveryCost  = BigDecimal.ZERO;
    @Column(name = "grand_total",    nullable = false) private BigDecimal grandTotal    = BigDecimal.ZERO;

    @Column(name = "delivery_address_id")                    private UUID deliveryAddressId;
    @Column(name = "delivery_mode_id")                       private UUID deliveryModeId;
    @Column(name = "payment_method", length = 20)            private String paymentMethod;
    @Column(name = "cod_surcharge", nullable = false)        private BigDecimal codSurcharge = BigDecimal.ZERO;

    @Column(name = "calculated", nullable = false)  private boolean calculated;
    @Column(name = "last_calculated_at")            private Instant lastCalculatedAt;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<CartEntry> entries = new ArrayList<>();

    protected Cart() {}

    public Cart(UUID storeId, String currency, String locale) {
        this.storeId = storeId;
        this.currency = currency;
        this.locale = locale;
    }

    /**
     * A cart with an owner from the outset.
     *
     * <p>Exactly one of the two applies: a customer id for a signed-in shopper,
     * or a guest token for one who is not. A cart with neither belongs to
     * nobody, which means it can be claimed by anybody who learns its id.
     */
    public Cart(UUID storeId, String currency, String locale,
                UUID customerId, String guestToken) {
        this(storeId, currency, locale);
        this.customerId = customerId;
        this.guestToken = guestToken;
    }

    public UUID getStoreId() { return storeId; }
    public UUID getCustomerId() { return customerId; }
    public String getGuestToken() { return guestToken; }
    public UUID getDeliveryAddressId() { return deliveryAddressId; }
    public String getGuestEmail() { return guestEmail; }
    public void setGuestEmail(String guestEmail) { this.guestEmail = guestEmail; }
    public void setStatus(String status) { this.status = status; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Instant getSavedAt() { return savedAt; }

    /** Sets the basket aside under a name the customer will recognise. */
    void save(String name, String description) {
        this.name = name;
        this.description = description;
        this.savedAt = Instant.now();
        this.status = "SAVED";
    }

    /**
     * Brings it back as the session cart.
     *
     * <p>The save attributes go with it: the cart is no longer parked, and a
     * cart that is both the active basket and a saved one would appear twice in
     * a client that lists each separately.
     */
    void restore() {
        this.name = null;
        this.description = null;
        this.savedAt = null;
        this.status = "ACTIVE";
    }

    /**
     * Strips the save attributes so the cleanup job treats it like any other
     * cart. Nothing is deleted here — that is the job's business, not this
     * request's.
     */
    void flagForDeletion() {
        this.name = null;
        this.description = null;
        this.savedAt = null;
        this.status = "ABANDONED";
    }
    public String getCurrency() { return currency; }
    public BigDecimal getDiscountTotal() { return discountTotal; }
    public String getLocale() { return locale; }
    public String getStatus() { return status; }
    public List<CartEntry> getEntries() { return Collections.unmodifiableList(entries); }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTaxTotal() { return taxTotal; }
    public BigDecimal getDeliveryCost() { return deliveryCost; }
    public BigDecimal getGrandTotal() { return grandTotal; }
    public boolean isCalculated() { return calculated; }
    public UUID getDeliveryModeId() { return deliveryModeId; }
    public String getPaymentMethod() { return paymentMethod; }
    public BigDecimal getCodSurcharge() { return codSurcharge; }

    void chooseDeliveryMode(UUID deliveryModeId) {
        this.deliveryModeId = deliveryModeId;
        invalidate();
    }

    void choosePaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
        invalidate();
    }

    public void setCustomerId(UUID customerId) { this.customerId = customerId; }
    public void setGuestToken(String guestToken) { this.guestToken = guestToken; }

    /**
     * Sets or clears where this cart ships to.
     *
     * <p>Does not touch {@code calculated}: total GST is the same amount
     * whichever state the parcel goes to — the destination decides only whether
     * it is levied as CGST+SGST or as IGST, and that split is made when the
     * order is placed. Clearing the flag here would make a customer re-price a
     * cart that has not changed in value.
     */
    public void setDeliveryAddressId(UUID deliveryAddressId) {
        this.deliveryAddressId = deliveryAddressId;
    }

    public Optional<CartEntry> entryFor(UUID variantId) {
        return entries.stream().filter(e -> e.getVariantId().equals(variantId)).findFirst();
    }

    CartEntry addEntry(UUID variantId, int quantity) {
        CartEntry entry = new CartEntry(this, variantId, quantity, entries.size() * 10);
        entries.add(entry);
        invalidate();
        return entry;
    }

    void removeEntry(CartEntry entry) {
        entries.remove(entry);
        invalidate();
    }

    /** Any mutation invalidates the totals — checkout refuses an uncalculated cart. */
    void invalidate() {
        this.calculated = false;
    }

    void applyTotals(BigDecimal subtotal, BigDecimal discountTotal, BigDecimal taxTotal,
                     BigDecimal deliveryCost, BigDecimal codSurcharge) {
        this.subtotal = subtotal;
        this.discountTotal = discountTotal;
        this.taxTotal = taxTotal;
        this.deliveryCost = deliveryCost;
        this.codSurcharge = codSurcharge;
        // Prices are GST-inclusive in India, so tax is already inside the subtotal
        // and must not be added again. Adding it is the classic double-tax bug.
        // Delivery and the COD surcharge ARE additional and do get added.
        this.grandTotal = subtotal.subtract(discountTotal).add(deliveryCost).add(codSurcharge);
        this.calculated = true;
        this.lastCalculatedAt = Instant.now();
    }

    public void markOrdered() { this.status = "ORDERED"; }
}
