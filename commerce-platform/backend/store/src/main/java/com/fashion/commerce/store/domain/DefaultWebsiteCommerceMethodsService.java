package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.WebsiteCommerceMethodsService;
import com.fashion.commerce.store.persistence.WebsiteDeliveryMethodRepository;
import com.fashion.commerce.store.persistence.WebsitePaymentMethodRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultWebsiteCommerceMethodsService implements WebsiteCommerceMethodsService {

    private final WebsitePaymentMethodRepository paymentMethods;
    private final WebsiteDeliveryMethodRepository deliveryMethods;
    private final JdbcTemplate jdbc;

    DefaultWebsiteCommerceMethodsService(WebsitePaymentMethodRepository paymentMethods,
                                         WebsiteDeliveryMethodRepository deliveryMethods,
                                         JdbcTemplate jdbc) {
        this.paymentMethods = paymentMethods;
        this.deliveryMethods = deliveryMethods;
        this.jdbc = jdbc;
    }

    // -------------------------------------------------------------- payment

    @Override
    @Transactional(readOnly = true)
    public List<MerchantAccountRef> availableMerchantAccounts() {
        return jdbc.query("SELECT id, gateway, merchant_id, active FROM merchant_account ORDER BY gateway",
            (rs, n) -> new MerchantAccountRef(rs.getObject("id", UUID.class), rs.getString("gateway"),
                rs.getString("merchant_id"), rs.getBoolean("active")));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentMethodView> paymentMethods(UUID websiteId) {
        return paymentMethodsForMarket(websiteId, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentMethodView> paymentMethodsForMarket(UUID websiteId, UUID websiteMarketId) {
        List<PaymentMethodView> websiteSet = paymentMethods
            .findByWebsiteIdOrderByDisplayOrder(websiteId).stream()
            .map(this::toPaymentView).toList();

        if (websiteMarketId == null) return websiteSet;

        Long overrides = jdbc.queryForObject(
            "SELECT count(*) FROM website_market_payment_method WHERE website_market_id = ?",
            Long.class, websiteMarketId);
        // No rows means inherit, which is not the same as an empty set: a market
        // that deliberately offers nothing has rows, all disabled.
        if (overrides == null || overrides == 0) return websiteSet;

        List<UUID> allowed = jdbc.queryForList("""
            SELECT merchant_account_id FROM website_market_payment_method
             WHERE website_market_id = ? AND enabled
             ORDER BY display_order
            """, UUID.class, websiteMarketId);

        return websiteSet.stream()
            .filter(method -> allowed.contains(method.merchantAccountId()))
            .toList();
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public PaymentMethodView addPaymentMethod(UUID websiteId, UUID merchantAccountId) {
        if (paymentMethods.existsByWebsiteIdAndMerchantAccountId(websiteId, merchantAccountId)) {
            throw BusinessException.conflict("website.payment_method_already_added",
                "This merchant account is already enabled on this website");
        }
        WebsitePaymentMethod method = new WebsitePaymentMethod(websiteId, merchantAccountId);
        if (paymentMethods.findByWebsiteIdAndPrimaryTrue(websiteId).isEmpty()) {
            method.makeDefault();
        }
        return toPaymentView(paymentMethods.save(method));
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void removePaymentMethod(UUID paymentMethodId) {
        paymentMethods.delete(requirePayment(paymentMethodId));
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public PaymentMethodView setDefaultPaymentMethod(UUID paymentMethodId) {
        WebsitePaymentMethod method = requirePayment(paymentMethodId);
        paymentMethods.findByWebsiteIdAndPrimaryTrue(method.getWebsiteId())
            .filter(current -> !current.getId().equals(paymentMethodId))
            .ifPresent(current -> {
                current.clearDefault();
                paymentMethods.saveAndFlush(current);
            });
        method.makeDefault();
        return toPaymentView(method);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public PaymentMethodView setPaymentMethodEnabled(UUID paymentMethodId, boolean enabled) {
        WebsitePaymentMethod method = requirePayment(paymentMethodId);
        method.setEnabled(enabled);
        return toPaymentView(method);
    }

    // ------------------------------------------------------------- delivery

    @Override
    @Transactional(readOnly = true)
    public List<DeliveryModeRef> availableDeliveryModes() {
        return jdbc.query("""
            SELECT dm.id, dm.code, dm.active, t.name
              FROM delivery_mode dm
              LEFT JOIN delivery_mode_translation t ON t.delivery_mode_id = dm.id AND t.locale = 'en-IN'
             ORDER BY dm.code
            """,
            (rs, n) -> new DeliveryModeRef(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name") != null ? rs.getString("name") : rs.getString("code"),
                rs.getBoolean("active")));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeliveryMethodView> deliveryMethods(UUID websiteId) {
        return deliveryMethods.findByWebsiteIdOrderByDisplayOrder(websiteId).stream()
            .map(this::toDeliveryView).toList();
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public DeliveryMethodView addDeliveryMethod(UUID websiteId, UUID deliveryModeId) {
        if (deliveryMethods.existsByWebsiteIdAndDeliveryModeId(websiteId, deliveryModeId)) {
            throw BusinessException.conflict("website.delivery_method_already_added",
                "This delivery mode is already enabled on this website");
        }
        WebsiteDeliveryMethod method = new WebsiteDeliveryMethod(websiteId, deliveryModeId);
        if (deliveryMethods.findByWebsiteIdAndPrimaryTrue(websiteId).isEmpty()) {
            method.makeDefault();
        }
        return toDeliveryView(deliveryMethods.save(method));
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public void removeDeliveryMethod(UUID deliveryMethodId) {
        deliveryMethods.delete(requireDelivery(deliveryMethodId));
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public DeliveryMethodView setDefaultDeliveryMethod(UUID deliveryMethodId) {
        WebsiteDeliveryMethod method = requireDelivery(deliveryMethodId);
        deliveryMethods.findByWebsiteIdAndPrimaryTrue(method.getWebsiteId())
            .filter(current -> !current.getId().equals(deliveryMethodId))
            .ifPresent(current -> {
                current.clearDefault();
                deliveryMethods.saveAndFlush(current);
            });
        method.makeDefault();
        return toDeliveryView(method);
    }

    @Override
    @Transactional
    @EvictsCommerceConfiguration
    public DeliveryMethodView setDeliveryMethodEnabled(UUID deliveryMethodId, boolean enabled) {
        WebsiteDeliveryMethod method = requireDelivery(deliveryMethodId);
        method.setEnabled(enabled);
        return toDeliveryView(method);
    }

    // ---------------------------------------------------------------- misc

    private WebsitePaymentMethod requirePayment(UUID id) {
        return paymentMethods.findById(id)
            .orElseThrow(() -> BusinessException.notFound("WebsitePaymentMethod", id.toString()));
    }

    private WebsiteDeliveryMethod requireDelivery(UUID id) {
        return deliveryMethods.findById(id)
            .orElseThrow(() -> BusinessException.notFound("WebsiteDeliveryMethod", id.toString()));
    }

    private PaymentMethodView toPaymentView(WebsitePaymentMethod m) {
        String[] gatewayAndMerchant = jdbc.query(
            "SELECT gateway, merchant_id FROM merchant_account WHERE id = ?",
            (rs, n) -> new String[] { rs.getString("gateway"), rs.getString("merchant_id") },
            m.getMerchantAccountId()).stream().findFirst().orElse(new String[] { null, null });
        return new PaymentMethodView(m.getId(), m.getWebsiteId(), m.getMerchantAccountId(),
            gatewayAndMerchant[0], gatewayAndMerchant[1], m.getDisplayOrder(), m.isPrimary(), m.isEnabled());
    }

    private DeliveryMethodView toDeliveryView(WebsiteDeliveryMethod m) {
        String[] codeAndName = jdbc.query("""
            SELECT dm.code, t.name FROM delivery_mode dm
              LEFT JOIN delivery_mode_translation t ON t.delivery_mode_id = dm.id AND t.locale = 'en-IN'
             WHERE dm.id = ?
            """,
            (rs, n) -> new String[] { rs.getString("code"), rs.getString("name") },
            m.getDeliveryModeId()).stream().findFirst().orElse(new String[] { null, null });
        String name = codeAndName[1] != null ? codeAndName[1] : codeAndName[0];
        return new DeliveryMethodView(m.getId(), m.getWebsiteId(), m.getDeliveryModeId(), codeAndName[0],
            name, m.getDisplayOrder(), m.isPrimary(), m.isEnabled());
    }
}
