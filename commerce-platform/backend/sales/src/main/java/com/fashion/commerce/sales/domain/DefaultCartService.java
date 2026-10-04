package com.fashion.commerce.sales.domain;
import com.fashion.commerce.delivery.api.DeliveryDirectory;

import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.promotion.api.VoucherService;
import com.fashion.commerce.catalog.api.VariantSummary;
import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.tax.api.TaxBreakdown;
import com.fashion.commerce.tax.api.TaxCalculator;
import com.fashion.commerce.sales.api.CartContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import com.fashion.commerce.sales.persistence.CartRepository;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.PaymentEligibilityService;
import com.fashion.commerce.shared.money.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
class DefaultCartService implements CartService {

    private final CartRepository carts;
    private final ProductQueryService products;
    private final TaxCalculator tax;
    private final DeliveryDirectory delivery;
    private final InventoryService inventory;
    private final CartCalculationService calculation;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final PaymentEligibilityService paymentEligibility;

    DefaultCartService(CartRepository carts, ProductQueryService products,
                       TaxCalculator tax, DeliveryDirectory delivery,
                       InventoryService inventory, CartCalculationService calculation,
                       org.springframework.jdbc.core.JdbcTemplate jdbc,
                       PaymentEligibilityService paymentEligibility) {
        this.carts = carts;
        this.products = products;
        this.tax = tax;
        this.delivery = delivery;
        this.inventory = inventory;
        this.calculation = calculation;
        this.jdbc = jdbc;
        this.paymentEligibility = paymentEligibility;
    }

    @Override
    @Transactional
    public CartView create(UUID storeId, String currency, String locale) {
        return create(storeId, currency, locale, ambientContext());
    }

    @Override
    @Transactional
    public CartView create(UUID storeId, String currency, String locale, CartContext context) {
        Cart cart = new Cart(storeId, currency, locale);
        initialise(cart, context);
        return recalculate(carts.save(cart));
    }

    /**
     * Records the context before the cart's first calculation.
     *
     * <p>Before, not after: that first recalculate resolves prices, and a cart
     * whose market arrives afterwards has already been priced against the wrong
     * one.
     */
    /**
     * Everything every new cart needs, wherever it was created.
     *
     * <p>One place, because cart_number is NOT NULL and a creation path that
     * skips it fails at insert — which is exactly what cloneSaved did until this
     * was pulled out of {@code bind}. A cart is created in four places and the
     * next one will not remember either.
     */
    /**
     * The context of the request creating this cart.
     *
     * <p>The overloads without an explicit context used to default to
     * {@link CartContext#NONE}, which made "I did not pass one" and "there is
     * none" the same thing. They are not: the OCC surface called those overloads
     * on requests that had a perfectly good market bound, and every cart it
     * created was market-less — priced, stocked and discounted outside the market
     * model while the storefront's carts were inside it.
     *
     * <p>Still NONE when nothing is bound, which is what a background job or a
     * pre-market client gets.
     */
    private static CartContext ambientContext() {
        return CommerceContextHolder.find().map(CartContext::from).orElse(CartContext.NONE);
    }

    private Cart initialise(Cart cart, CartContext context) {
        CartContext resolved = context == null ? CartContext.NONE : context;
        cart.bindContext(resolved.websiteId(), resolved.marketId(),
            resolved.websiteMarketId(), resolved.channelId(), resolved.country());
        cart.assignNumber(nextCartNumber());
        // Read from the customer, not from the caller: a request that could name
        // its own organization could name somebody else's.
        if (cart.getCustomerId() != null) {
            cart.assignOrganization(organizationOf(cart.getCustomerId()));
        }
        return cart;
    }

    /** Sequence-backed like order_number: short enough to read out, hard to mistype. */
    private String nextCartNumber() {
        Long n = jdbc.queryForObject("SELECT nextval('cart_number_seq')", Long.class);
        return "CRT-%d".formatted(n);
    }

    private UUID organizationOf(UUID customerId) {
        // Indexed rather than Stream.findFirst(): a consumer's organization_id is
        // legitimately null, and findFirst() throws NullPointerException on a null
        // first element rather than returning an empty Optional.
        List<UUID> found = jdbc.query("SELECT organization_id FROM customer WHERE id = ?",
            (rs, n) -> rs.getObject(1, UUID.class), customerId);
        return found.isEmpty() ? null : found.get(0);
    }

    @Override
    @Transactional
    public CartView createFor(UUID storeId, String currency, String locale, UUID customerId) {
        return createFor(storeId, currency, locale, customerId, ambientContext());
    }

    @Override
    @Transactional
    public CartView createFor(UUID storeId, String currency, String locale, UUID customerId,
                              CartContext context) {
        if (customerId == null) {
            throw new IllegalArgumentException("customerId is required; use createGuest instead");
        }
        Cart cart = new Cart(storeId, currency, locale, customerId, null);
        initialise(cart, context);
        return recalculate(carts.save(cart));
    }

    @Override
    @Transactional
    public CartView createGuest(UUID storeId, String currency, String locale) {
        return createGuest(storeId, currency, locale, ambientContext());
    }

    @Override
    @Transactional
    public CartView createGuest(UUID storeId, String currency, String locale, CartContext context) {
        String token = guestToken();
        Cart cart = new Cart(storeId, currency, locale, null, token);
        initialise(cart, context);
        CartView created = recalculate(carts.save(cart));
        // Handed back exactly here. view() does not read the column, so this is
        // the only response that ever carries it.
        return new CartView(created.id(), created.currency(), created.status(), created.lines(),
            created.subtotal(), created.discountTotal(), created.taxTotal(),
            created.deliveryCost(), created.codSurcharge(), created.deliveryModeCode(),
            created.deliveryAddressId(), created.paymentMethod(), created.grandTotal(),
            created.calculated(), token,
            created.name(), created.description(), created.savedAt());
    }

    @Override
    @Transactional
    public CartView setDeliveryAddress(UUID cartId, UUID addressId) {
        Cart cart = require(cartId);
        cart.setDeliveryAddressId(addressId);
        // Deliberately not a recalculate(): the destination changes how GST is
        // split, never how much of it there is, and re-pricing here would clear
        // the calculated flag on a cart whose value has not moved.
        return view(cart);
    }

    @Override
    @Transactional
    public CartView clearDeliveryAddress(UUID cartId) {
        Cart cart = require(cartId);
        cart.setDeliveryAddressId(null);
        return view(cart);
    }

    /**
     * 256 bits from a cryptographic source.
     *
     * <p>This token is the only thing standing between an anonymous cart and
     * anybody else, so it has to be unguessable rather than merely unique — a
     * sequence or a timestamp would let carts be walked.
     */
    private static String guestToken() {
        byte[] bytes = new byte[32];
        new java.security.SecureRandom().nextBytes(bytes);
        StringBuilder hex = new StringBuilder(64);
        for (byte b : bytes) hex.append("%02x".formatted(b));
        return hex.toString();
    }

    @Override
    @Transactional
    public CartView addEntry(UUID cartId, UUID variantId, int quantity) {
        if (quantity < 1) {
            throw BusinessException.unprocessable("cart.quantity", "Quantity must be at least 1");
        }
        Cart cart = require(cartId);
        VariantSummary variant = requireSellable(variantId);

        // Adding the same SKU twice increases the line rather than duplicating it —
        // the schema's UNIQUE (cart_id, variant_id, is_gift) enforces this too, so
        // the alternative is a constraint violation rather than a second line.
        cart.entryFor(variant.id())
            .ifPresentOrElse(e -> e.setQuantity(e.getQuantity() + quantity),
                             () -> cart.addEntry(variant.id(), quantity));

        return recalculate(cart);
    }

    @Override
    @Transactional
    public CartView updateQuantity(UUID cartId, UUID variantId, int quantity) {
        Cart cart = require(cartId);
        CartEntry entry = cart.entryFor(variantId)
            .orElseThrow(() -> BusinessException.notFound("CartEntry", variantId));

        if (quantity <= 0) cart.removeEntry(entry);
        else entry.setQuantity(quantity);

        return recalculate(cart);
    }

    @Override
    @Transactional
    public CartView removeEntry(UUID cartId, UUID variantId) {
        Cart cart = require(cartId);
        cart.entryFor(variantId).ifPresent(cart::removeEntry);
        return recalculate(cart);
    }

    @Override
    @Transactional
    public CartView setDeliveryMode(UUID cartId, String deliveryModeCode) {
        Cart cart = require(cartId);
        if (deliveryModeCode == null) {
            // Clearing is a legitimate step, not a missing argument: a customer
            // who changes the delivery address may invalidate the mode they had
            // chosen, and the cart must be able to go back to having none.
            cart.chooseDeliveryMode(null);
            return recalculate(cart);
        }
        if (!delivery.storeOffers(cart.getStoreId(), cart.getCurrency(), deliveryModeCode,
                cart.getWebsiteMarketId(), cart.getCountry())) {
            // "here", not "for this store": the mode may well be one the store
            // runs and this market does not, and telling an operator the store
            // lacks it sends them to the wrong screen to fix it.
            throw BusinessException.unprocessable("cart.delivery_mode_unavailable",
                "%s is not available here".formatted(deliveryModeCode));
        }
        cart.chooseDeliveryMode(deliveryModeId(deliveryModeCode));
        return recalculate(cart);
    }

    @Override
    @Transactional
    public CartView setPaymentMethod(UUID cartId, String paymentMethod) {
        Cart cart = require(cartId);

        // COD's own policy is checked first so its refusal keeps its own words.
        // The generic eligibility message lists what is available, which is
        // useful — but "cash on delivery is not offered by this store" is the
        // answer to the single most common support question in Indian checkout,
        // and losing it to a generic list would be a worse error for a worse
        // reason.
        if ("COD".equals(paymentMethod)) {
            var policy = delivery.codPolicy(cart.getStoreId(), cart.getCurrency(),
                cart.getCountry());
            if (!policy.enabled()) {
                throw BusinessException.unprocessable("cart.cod_unavailable", policy.reason());
            }
            // The cap exists because return-to-origin losses on a high-value COD
            // parcel exceed the margin on it. Enforced here rather than at payment,
            // so the customer is never shown a total they cannot actually pay.
            if (policy.maxOrderValue() != null
                    && cart.getSubtotal().compareTo(policy.maxOrderValue()) > 0) {
                throw BusinessException.unprocessable("cart.cod_over_limit",
                    "Cash on delivery is not available above %s".formatted(policy.maxOrderValueLabel()));
            }
        }

        // What this market actually offers, not a hard-coded pair. The cart used
        // to accept any of {PREPAID, COD} while the WebsiteMarket configured
        // merchant accounts nobody consulted here — configuration that read as
        // enforced and was not.
        paymentEligibility.requireAvailable(cart.getStoreId(), cart.getWebsiteId(),
            cart.getWebsiteMarketId(), paymentMethod);

        cart.choosePaymentMethod(paymentMethod);
        return recalculate(cart);
    }

    @Override
    @Transactional
    public CartView touch(UUID cartId) {
        // Writes: recalculate persists the new totals, so this must not be a
        // read-only transaction or the discount silently fails to stick.
        return recalculate(require(cartId));
    }

    @Override
    @Transactional(readOnly = true)
    public CartView get(UUID cartId) {
        // Deliberately not require(): that guards *mutation*, and refuses any
        // cart that is not ACTIVE. Reading is legitimate whatever the status —
        // a saved cart, an ordered one and an abandoned one can all be shown.
        return view(carts.findById(cartId)
            .orElseThrow(() -> BusinessException.notFound("Cart", cartId)));
    }

    // ------------------------------------------------------ calculation

    /**
     * Re-prices every line from scratch against the current price rows.
     *
     * <p>Deliberately not incremental. A cart can sit for days across a sale
     * starting or ending, so carrying a previously computed price forward would
     * let a customer check out at a price that no longer exists. Re-resolving is
     * cheap and is the only way the total is guaranteed to be chargeable.
     */
    /**
     * Totals the cart through the calculation pipeline.
     *
     * <p>This method used to hold every step inline — price, tax, delivery ladder,
     * vouchers, COD. Each new dimension was threaded through it, and the only way
     * to test "does delivery follow the subtotal" was to build a cart and read the
     * total. The stages now own that, and this owns when it runs.
     */
    private CartView recalculate(Cart cart) {
        CartCalculationService.CalculatedTotals totals = calculation.calculate(cart);
        cart.applyTotals(totals.subtotal(), totals.discountTotal(), totals.taxTotal(),
            totals.deliveryCost(), totals.codSurcharge());
        return view(cart);
    }

    private BigDecimal deliveryCostFor(Cart cart, BigDecimal subtotal) {
        if (cart.getDeliveryModeId() == null) return BigDecimal.ZERO;

        String modeCode = deliveryModeCode(cart.getDeliveryModeId());
        return delivery.applicableRungs(cart.getStoreId(), cart.getCurrency(), subtotal,
                cart.getWebsiteMarketId(), cart.getCountry()).stream()
            .filter(r -> r.modeCode().equals(modeCode))
            .map(DeliveryDirectory.Rung::cost)
            .findFirst()
            // No rung the subtotal reaches means the ladder has no floor row; a
            // missing price must not silently become free shipping.
            .orElseThrow(() -> BusinessException.unprocessable("cart.no_delivery_price",
                "No delivery price is configured for %s at this order value".formatted(modeCode)));
    }

    private UUID deliveryModeId(String code) {
        List<UUID> ids = jdbc.queryForList(
            "SELECT id FROM delivery_mode WHERE code = ? AND active", UUID.class, code);
        if (ids.isEmpty()) throw BusinessException.notFound("DeliveryMode", code);
        return ids.getFirst();
    }

    private String deliveryModeCode(UUID id) {
        return jdbc.queryForObject("SELECT code FROM delivery_mode WHERE id = ?", String.class, id);
    }

    @Override
    @Transactional
    public CartView setEmail(UUID cartId, String email) {
        Cart cart = require(cartId);
        cart.setGuestEmail(email == null || email.isBlank() ? null : email.trim());
        return view(cart);
    }

    @Override
    @Transactional
    public CartView claim(UUID cartId, UUID customerId) {
        Cart cart = require(cartId);
        if (cart.getCustomerId() != null && !cart.getCustomerId().equals(customerId)) {
            throw BusinessException.forbidden("cart.owned",
                "This cart already belongs to someone else");
        }
        cart.setCustomerId(customerId);
        // The token was the credential for an unowned cart. Whoever still holds
        // a copy must stop being able to reach it the moment it has an owner.
        cart.setGuestToken(null);
        return view(cart);
    }

    @Override
    @Transactional
    public CartView merge(UUID sourceCartId, UUID targetCartId) {
        Cart source = carts.findById(sourceCartId)
            .orElseThrow(() -> BusinessException.notFound("Cart", sourceCartId));
        Cart target = require(targetCartId);
        if (source.getId().equals(target.getId())) return recalculate(target);

        for (CartEntry entry : List.copyOf(source.getEntries())) {
            // Quantities add. A shopper who put two in before signing in and one
            // after wants three — overwriting silently loses what they chose first.
            target.entryFor(entry.getVariantId()).ifPresentOrElse(
                existing -> existing.setQuantity(existing.getQuantity() + entry.getQuantity()),
                () -> target.addEntry(entry.getVariantId(), entry.getQuantity()));
        }
        source.setStatus("MERGED");
        source.setGuestToken(null);
        return recalculate(target);
    }

    @Override
    @Transactional
    public void discard(UUID cartId) {
        carts.findById(cartId).ifPresent(cart -> {
            // Never deleted. An abandoned basket is the most useful row in this
            // table, and a customer clearing their cart is not a reason to lose it.
            cart.setStatus("ABANDONED");
            cart.setGuestToken(null);
        });
    }

    @Override
    @Transactional
    public CartView save(UUID cartId, String name, String description) {
        Cart cart = carts.findById(cartId)
            .orElseThrow(() -> BusinessException.notFound("Cart", cartId));
        if (cart.getCustomerId() == null) {
            // There is nobody to save it for, and nowhere to list it afterwards.
            throw BusinessException.unprocessable("cart.save_requires_customer",
                "Only a signed-in customer can save a cart");
        }
        if (!"ACTIVE".equals(cart.getStatus()) && !"SAVED".equals(cart.getStatus())) {
            throw BusinessException.conflict("cart.not_active",
                "A %s cart cannot be saved".formatted(cart.getStatus().toLowerCase()));
        }
        String chosen = name == null || name.isBlank()
            ? "Saved cart" : name.trim();
        requireNameIsFree(cart.getCustomerId(), chosen, cart.getId());

        cart.save(chosen, description);
        return view(cart);
    }

    @Override
    @Transactional
    public CartView restore(UUID cartId) {
        Cart cart = requireSaved(cartId);
        cart.restore();
        // Re-priced on the way back: it may have been parked for months, and the
        // totals it was saved with are the ones the customer would otherwise be
        // shown at checkout.
        return recalculate(cart);
    }

    @Override
    @Transactional
    public CartView flagForDeletion(UUID cartId) {
        Cart cart = requireSaved(cartId);
        CartView before = view(cart);
        cart.flagForDeletion();
        // The response describes what was flagged, so a client can confirm which
        // basket it just gave up; the cart itself no longer carries a name.
        return before;
    }

    @Override
    @Transactional
    public CartView cloneSaved(UUID cartId, String name, String description) {
        Cart source = requireSaved(cartId);
        String chosen = name == null || name.isBlank()
            ? source.getName() + " (copy)" : name.trim();
        requireNameIsFree(source.getCustomerId(), chosen, null);

        // Inherits the source's commercial context: a copy of a basket is the
        // same basket, and re-resolving would price it against whatever market
        // the copying request happened to be in.
        Cart copy = carts.save(initialise(
            new Cart(source.getStoreId(), source.getCurrency(), source.getLocale(),
                source.getCustomerId(), null),
            new CartContext(source.getWebsiteId(), source.getMarketId(),
                source.getWebsiteMarketId(), source.getChannelId(), source.getCountry())));
        for (CartEntry entry : source.getEntries()) {
            copy.addEntry(entry.getVariantId(), entry.getQuantity());
        }
        copy.save(chosen, description == null ? source.getDescription() : description);

        recalculate(copy);
        return view(copy);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CartView> savedCarts(UUID customerId, UUID storeId, int page, int size) {
        int limit = Math.max(size, 1);
        return jdbc.queryForList("""
            SELECT id FROM cart
             WHERE customer_id = ? AND store_id = ? AND status = 'SAVED'
             ORDER BY saved_at DESC
             LIMIT ? OFFSET ?
            """, UUID.class, customerId, storeId, limit, Math.max(page, 0) * limit)
            .stream().map(this::get).toList();
    }

    private Cart requireSaved(UUID cartId) {
        Cart cart = carts.findById(cartId)
            .orElseThrow(() -> BusinessException.notFound("Cart", cartId));
        if (!"SAVED".equals(cart.getStatus())) {
            throw BusinessException.notFound("SavedCart", cartId);
        }
        return cart;
    }

    /**
     * Checked here rather than left to the unique index, so the caller gets a
     * conflict naming the clash instead of a constraint violation.
     */
    private void requireNameIsFree(UUID customerId, String name, UUID exceptCartId) {
        List<UUID> clashes = jdbc.queryForList("""
            SELECT id FROM cart
             WHERE customer_id = ? AND status = 'SAVED' AND lower(name) = lower(?)
            """, UUID.class, customerId, name);
        if (clashes.stream().anyMatch(id -> !id.equals(exceptCartId))) {
            throw BusinessException.conflict("cart.save_name_taken",
                "You already have a saved cart called \"%s\"".formatted(name));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<CartIssue> validate(UUID cartId) {
        Cart cart = carts.findById(cartId)
            .orElseThrow(() -> BusinessException.notFound("Cart", cartId));

        List<CartIssue> issues = new ArrayList<>();
        for (CartEntry entry : cart.getEntries()) {
            VariantSummary variant = products.findVariant(entry.getVariantId()).orElse(null);
            if (variant == null || !variant.isSellable()) {
                issues.add(new CartIssue("unavailable", entry.getVariantId(),
                    variant == null ? null : variant.sku(), entry.getQuantity(), 0,
                    "This item is no longer available"));
                continue;
            }
            int available = inventory.availableInStore(entry.getVariantId(), cart.getStoreId());
            if (available <= 0) {
                issues.add(new CartIssue("noStock", entry.getVariantId(), variant.sku(),
                    entry.getQuantity(), 0, "This item is out of stock"));
            } else if (available < entry.getQuantity()) {
                // Reported rather than silently trimmed: the customer chose the
                // quantity, and a basket that quietly shrinks between the cart
                // page and the payment screen is how disputes start.
                issues.add(new CartIssue("lowStock", entry.getVariantId(), variant.sku(),
                    entry.getQuantity(), available,
                    "Only %d left".formatted(available)));
            }
        }
        return issues;
    }

    /** The placeholder only survives for a line that was never priced. */
    private static String orUnknown(String sku) { return sku == null ? "?" : sku; }

    private CartView view(Cart cart) {
        List<CartView.CartLine> lines = cart.getEntries().stream()
            .map(e -> {
                VariantSummary variant = products.findVariant(e.getVariantId()).orElse(null);
                // The line's own description wins when the product no longer
                // resolves. Before this the customer saw "?" and no name beside a
                // real price — a row they could not identify and could not judge.
                return new CartView.CartLine(
                    e.getId(), e.getVariantId(),
                    variant != null ? variant.sku() : orUnknown(e.getSku()),
                    variant == null ? null : variant.productCode(),
                    variant != null ? variant.productName() : e.getProductName(),
                    products.primaryImageUrl(e.getVariantId()).orElse(null),
                    e.getQuantity(), e.getBaseUnitPrice(), e.getTaxAmount(), e.getLineTotal());
            })
            .toList();

        return new CartView(cart.getId(), cart.getCurrency(), cart.getStatus(), lines,
            cart.getSubtotal(), cart.getDiscountTotal(), cart.getTaxTotal(),
            cart.getDeliveryCost(), cart.getCodSurcharge(),
            cart.getDeliveryModeId() == null ? null : deliveryModeCode(cart.getDeliveryModeId()),
            cart.getDeliveryAddressId(),
            cart.getPaymentMethod(), cart.getGrandTotal(), cart.isCalculated(), null,
            cart.getName(), cart.getDescription(), cart.getSavedAt());
    }

    private Cart require(UUID cartId) {
        Cart cart = carts.findById(cartId)
            .orElseThrow(() -> BusinessException.notFound("Cart", cartId));
        if (!"ACTIVE".equals(cart.getStatus())) {
            throw BusinessException.conflict("cart.not_active",
                "Cart %s is %s and can no longer be modified".formatted(cartId, cart.getStatus()));
        }
        return cart;
    }

    private VariantSummary requireSellable(UUID variantId) {
        VariantSummary variant = products.findVariant(variantId)
            .orElseThrow(() -> BusinessException.notFound("Variant", variantId));
        if (!variant.isSellable()) {
            throw BusinessException.unprocessable("cart.not_sellable",
                "%s is %s and cannot be ordered".formatted(variant.sku(), variant.status()));
        }
        return variant;
    }
}
