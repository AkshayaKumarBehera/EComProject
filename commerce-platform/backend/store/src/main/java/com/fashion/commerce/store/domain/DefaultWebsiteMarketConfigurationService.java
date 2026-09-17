package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService;
import com.fashion.commerce.store.persistence.WebsiteMarketDeliveryMethodRepository;
import com.fashion.commerce.store.persistence.WebsiteMarketPaymentMethodRepository;
import com.fashion.commerce.store.persistence.WebsiteMarketPromotionRepository;
import com.fashion.commerce.store.persistence.WebsiteMarketRepository;
import com.fashion.commerce.store.persistence.WebsiteMarketWarehouseRepository;
import com.fashion.commerce.store.persistence.WebsiteRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The four collection overrides, and the subset rule that keeps them honest.
 *
 * <p>Reads of other modules' tables go through {@link JdbcTemplate} rather than
 * their repositories, for the same reason the rest of this module does it: the
 * store module depends only on {@code shared}, and {@code catalog} already
 * depends on {@code store}, so importing a payment or inventory type here would
 * invert the module graph. What crosses the boundary is a row shape, not a type.
 */
@Service
class DefaultWebsiteMarketConfigurationService implements WebsiteMarketConfigurationService {

    private final WebsiteMarketRepository websiteMarkets;
    private final WebsiteRepository websites;
    private final WebsiteMarketPaymentMethodRepository payments;
    private final WebsiteMarketDeliveryMethodRepository deliveries;
    private final WebsiteMarketWarehouseRepository warehouses;
    private final WebsiteMarketPromotionRepository promotions;
    private final JdbcTemplate jdbc;

    DefaultWebsiteMarketConfigurationService(
            WebsiteMarketRepository websiteMarkets, WebsiteRepository websites,
            WebsiteMarketPaymentMethodRepository payments,
            WebsiteMarketDeliveryMethodRepository deliveries,
            WebsiteMarketWarehouseRepository warehouses,
            WebsiteMarketPromotionRepository promotions, JdbcTemplate jdbc) {
        this.websiteMarkets = websiteMarkets;
        this.websites = websites;
        this.payments = payments;
        this.deliveries = deliveries;
        this.warehouses = warehouses;
        this.promotions = promotions;
        this.jdbc = jdbc;
    }

    // --------------------------------------------------------------- payment

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentView> paymentMethods(UUID websiteId, UUID websiteMarketId) {
        WebsiteMarket market = require(websiteId, websiteMarketId);
        if (!payments.existsByIdWebsiteMarketId(market.getId())) {
            return inherited(availablePaymentMethods(websiteId, websiteMarketId));
        }
        var overridden = payments.findByIdWebsiteMarketIdOrderByDisplayOrderAsc(market.getId());
        var available = index(availablePaymentMethods(websiteId, websiteMarketId));
        return overridden.stream()
            .map(row -> view(row.getId().getMerchantAccountId(), available,
                row.isEnabled(), row.getDisplayOrder()))
            .toList();
    }

    /**
     * What the website offers this market — the ceiling the subset rule enforces.
     *
     * <p>Scoped through {@code store_merchant_account}, not every merchant
     * account on the platform. Reading globally is already loose under one
     * store; under a website spanning several markets it would offer one
     * store's gateways to another's checkout.
     */
    @Override
    @Transactional(readOnly = true)
    public List<AvailableView> availablePaymentMethods(UUID websiteId, UUID websiteMarketId) {
        require(websiteId, websiteMarketId);
        return jdbc.query("""
            SELECT DISTINCT ma.id, ma.gateway, ma.merchant_id
              FROM website_payment_method wpm
              JOIN merchant_account ma ON ma.id = wpm.merchant_account_id
              JOIN website w ON w.id = wpm.website_id
              JOIN store_merchant_account sma
                ON sma.merchant_account_id = ma.id AND sma.store_id = w.store_id AND sma.active
             WHERE wpm.website_id = ? AND wpm.enabled AND ma.active
             ORDER BY ma.gateway
            """,
            (rs, n) -> new AvailableView(rs.getObject("id", UUID.class),
                rs.getString("gateway"), rs.getString("merchant_id")),
            websiteId);
    }

    @Override
    @Transactional
    public void setPaymentMethods(UUID websiteId, UUID websiteMarketId, List<Assignment> assignments) {
        WebsiteMarket market = require(websiteId, websiteMarketId);
        checkSubset(assignments, availablePaymentMethods(websiteId, websiteMarketId), "payment method");
        payments.deleteByIdWebsiteMarketId(market.getId());
        payments.flush();
        assignments.forEach(a -> {
            var row = new WebsiteMarketPaymentMethod(
                new WebsiteMarketPaymentMethodId(market.getId(), a.targetId()));
            row.setEnabled(a.enabled());
            row.setDisplayOrder((short) a.order());
            payments.save(row);
        });
    }

    // -------------------------------------------------------------- delivery

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentView> deliveryMethods(UUID websiteId, UUID websiteMarketId) {
        WebsiteMarket market = require(websiteId, websiteMarketId);
        if (!deliveries.existsByIdWebsiteMarketId(market.getId())) {
            return inherited(availableDeliveryMethods(websiteId, websiteMarketId));
        }
        var available = index(availableDeliveryMethods(websiteId, websiteMarketId));
        return deliveries.findByIdWebsiteMarketIdOrderByDisplayOrderAsc(market.getId()).stream()
            .map(row -> view(row.getId().getDeliveryModeId(), available,
                row.isEnabled(), row.getDisplayOrder()))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvailableView> availableDeliveryMethods(UUID websiteId, UUID websiteMarketId) {
        require(websiteId, websiteMarketId);
        return jdbc.query("""
            SELECT dm.id, dm.code
              FROM website_delivery_method wdm
              JOIN delivery_mode dm ON dm.id = wdm.delivery_mode_id
             WHERE wdm.website_id = ? AND wdm.enabled AND dm.active
             ORDER BY dm.code
            """,
            (rs, n) -> new AvailableView(rs.getObject("id", UUID.class),
                rs.getString("code"), rs.getString("code")),
            websiteId);
    }

    @Override
    @Transactional
    public void setDeliveryMethods(UUID websiteId, UUID websiteMarketId, List<Assignment> assignments) {
        WebsiteMarket market = require(websiteId, websiteMarketId);
        checkSubset(assignments, availableDeliveryMethods(websiteId, websiteMarketId), "delivery method");
        deliveries.deleteByIdWebsiteMarketId(market.getId());
        deliveries.flush();
        assignments.forEach(a -> {
            var row = new WebsiteMarketDeliveryMethod(
                new WebsiteMarketDeliveryMethodId(market.getId(), a.targetId()));
            row.setEnabled(a.enabled());
            row.setDisplayOrder((short) a.order());
            deliveries.save(row);
        });
    }

    // ------------------------------------------------------------- warehouse

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentView> warehouses(UUID websiteId, UUID websiteMarketId) {
        WebsiteMarket market = require(websiteId, websiteMarketId);
        if (!warehouses.existsByIdWebsiteMarketId(market.getId())) {
            return inherited(availableWarehouses(websiteId, websiteMarketId));
        }
        var available = index(availableWarehouses(websiteId, websiteMarketId));
        return warehouses.findByIdWebsiteMarketIdOrderByFulfillmentPriorityDesc(market.getId()).stream()
            .map(row -> view(row.getId().getWarehouseId(), available,
                row.isEnabled(), row.getFulfillmentPriority()))
            .toList();
    }

    /** The store's warehouses: sourcing is a store capability the market narrows. */
    @Override
    @Transactional(readOnly = true)
    public List<AvailableView> availableWarehouses(UUID websiteId, UUID websiteMarketId) {
        require(websiteId, websiteMarketId);
        return jdbc.query("""
            SELECT w.id, w.code, w.name
              FROM website site
              JOIN store_warehouse sw ON sw.store_id = site.store_id
              JOIN warehouse w ON w.id = sw.warehouse_id
             WHERE site.id = ? AND w.active
             ORDER BY sw.priority DESC, w.code
            """,
            (rs, n) -> new AvailableView(rs.getObject("id", UUID.class),
                rs.getString("code"), rs.getString("name")),
            websiteId);
    }

    @Override
    @Transactional
    public void setWarehouses(UUID websiteId, UUID websiteMarketId, List<Assignment> assignments) {
        WebsiteMarket market = require(websiteId, websiteMarketId);
        checkSubset(assignments, availableWarehouses(websiteId, websiteMarketId), "warehouse");
        warehouses.deleteByIdWebsiteMarketId(market.getId());
        warehouses.flush();
        assignments.forEach(a -> {
            var row = new WebsiteMarketWarehouse(
                new WebsiteMarketWarehouseId(market.getId(), a.targetId()));
            row.setEnabled(a.enabled());
            row.setFulfillmentPriority((short) a.order());
            warehouses.save(row);
        });
    }

    // ------------------------------------------------------------- promotion

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentView> promotions(UUID websiteId, UUID websiteMarketId) {
        WebsiteMarket market = require(websiteId, websiteMarketId);
        if (!promotions.existsByIdWebsiteMarketId(market.getId())) {
            return inherited(availablePromotions(websiteId, websiteMarketId));
        }
        var available = index(availablePromotions(websiteId, websiteMarketId));
        return promotions.findByIdWebsiteMarketIdOrderByPriorityDesc(market.getId()).stream()
            .map(row -> view(row.getId().getPromotionId(), available,
                row.isEnabled(), row.getPriority()))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvailableView> availablePromotions(UUID websiteId, UUID websiteMarketId) {
        require(websiteId, websiteMarketId);
        return jdbc.query("""
            SELECT p.id, p.code
              FROM website site
              JOIN promotion_store ps ON ps.store_id = site.store_id
              JOIN promotion p ON p.id = ps.promotion_id
             WHERE site.id = ?
             ORDER BY p.code
            """,
            (rs, n) -> new AvailableView(rs.getObject("id", UUID.class),
                rs.getString("code"), rs.getString("code")),
            websiteId);
    }

    @Override
    @Transactional
    public void setPromotions(UUID websiteId, UUID websiteMarketId, List<Assignment> assignments) {
        WebsiteMarket market = require(websiteId, websiteMarketId);
        checkSubset(assignments, availablePromotions(websiteId, websiteMarketId), "promotion");
        promotions.deleteByIdWebsiteMarketId(market.getId());
        promotions.flush();
        assignments.forEach(a -> {
            var row = new WebsiteMarketPromotion(
                new WebsiteMarketPromotionId(market.getId(), a.targetId()));
            row.setEnabled(a.enabled());
            row.setPriority((short) a.order());
            promotions.save(row);
        });
    }

    // ----------------------------------------------------------------- reset

    @Override
    @Transactional
    public void resetToWebsiteDefault(UUID websiteId, UUID websiteMarketId, ConfigurationKind kind) {
        WebsiteMarket market = require(websiteId, websiteMarketId);
        // Deletes. Writing the website's current values in would look the same
        // in the back office and then stop tracking the website forever after.
        switch (kind) {
            case PAYMENT_METHOD  -> payments.deleteByIdWebsiteMarketId(market.getId());
            case DELIVERY_METHOD -> deliveries.deleteByIdWebsiteMarketId(market.getId());
            case WAREHOUSE       -> warehouses.deleteByIdWebsiteMarketId(market.getId());
            case PROMOTION       -> promotions.deleteByIdWebsiteMarketId(market.getId());
        }
    }

    // ----------------------------------------------------------------- shared

    private WebsiteMarket require(UUID websiteId, UUID websiteMarketId) {
        if (!websites.existsById(websiteId)) {
            throw BusinessException.notFound("Website", websiteId.toString());
        }
        return websiteMarkets.findById(websiteMarketId)
            .filter(wm -> wm.getWebsiteId().equals(websiteId))
            // Filtered by website rather than looked up alone: a market id from
            // another website must read as absent, not as someone else's row.
            .orElseThrow(() -> BusinessException.notFound("WebsiteMarket", websiteMarketId.toString()));
    }

    /**
     * A market may narrow the website's set, never widen it.
     *
     * <p>Rejected at write time rather than at checkout: a configuration that
     * saves and then cannot transact is the worse of the two failures, because
     * it looks finished.
     */
    private void checkSubset(List<Assignment> assignments, List<AvailableView> available, String what) {
        Set<UUID> allowed = available.stream().map(AvailableView::targetId).collect(Collectors.toSet());
        List<UUID> rejected = assignments.stream()
            .map(Assignment::targetId)
            .filter(id -> !allowed.contains(id))
            .toList();
        if (!rejected.isEmpty()) {
            throw BusinessException.unprocessable("website_market.unsupported_" + what.replace(' ', '_'),
                "The website does not offer this " + what + " — a market can narrow the website's "
                    + "set but cannot add to it");
        }
    }

    /** No override rows: every parent entry applies, flagged as inherited. */
    private static List<AssignmentView> inherited(List<AvailableView> available) {
        int[] order = {0};
        return available.stream()
            .map(a -> new AssignmentView(a.targetId(), a.code(), a.name(), true, order[0]++, true))
            .toList();
    }

    private static java.util.Map<UUID, AvailableView> index(List<AvailableView> available) {
        return available.stream().collect(
            Collectors.toMap(AvailableView::targetId, a -> a, (a, b) -> a, java.util.LinkedHashMap::new));
    }

    /**
     * An override may name something the website has since stopped offering. It
     * is shown rather than hidden — an operator cannot fix a row they cannot
     * see — with the id standing in for the name that is no longer resolvable.
     */
    private static AssignmentView view(UUID targetId, java.util.Map<UUID, AvailableView> available,
                                       boolean enabled, short order) {
        AvailableView match = available.get(targetId);
        return match == null
            ? new AssignmentView(targetId, targetId.toString(), "(no longer offered by the website)",
                enabled, order, false)
            : new AssignmentView(targetId, match.code(), match.name(), enabled, order, false);
    }
}
