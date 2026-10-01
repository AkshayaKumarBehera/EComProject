package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.PaymentEligibilityService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultPaymentEligibilityService implements PaymentEligibilityService {

    /**
     * What every existing cart and order means by "prepaid, unspecified".
     *
     * <p>Kept rather than migrated away: rows holding it recorded that the
     * customer chose to pay online, not <em>how</em>, and rewriting them to CARD
     * would invent a fact nobody captured. It is eligible whenever any prepaid
     * method is.
     */
    static final String LEGACY_PREPAID = "PREPAID";

    private final JdbcTemplate jdbc;

    DefaultPaymentEligibilityService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** A method the platform knows, before any market has an opinion about it. */
    private record KnownMethod(String code, boolean prepaid) {}

    @Override
    @Transactional(readOnly = true)
    public List<PaymentOption> availableFor(UUID storeId, UUID websiteId, UUID websiteMarketId) {
        if (websiteMarketId == null) {
            // A store-only context: no market has restricted anything, so the
            // store's own capability is the whole answer. Pre-market clients
            // must keep working exactly as they did.
            return storeCapability(storeId, websiteId, null);
        }
        // Presence is asked separately from the enabled list, and that is the
        // whole three-state rule. Testing the enabled list for emptiness makes
        // "rows present, none enabled" indistinguishable from "no rows", so a
        // market that deliberately takes no payment would silently inherit the
        // store's methods and start accepting cards again.
        if (!hasPaymentOverride(websiteMarketId)) {
            return storeCapability(storeId, websiteId, websiteMarketId);
        }
        return configuredOptions(storeId, websiteId, websiteMarketId);
    }

    @Override
    @Transactional(readOnly = true)
    public void requireAvailable(UUID storeId, UUID websiteId, UUID websiteMarketId,
                                 String paymentMethod) {
        if (paymentMethod == null || paymentMethod.isBlank()) {
            throw BusinessException.unprocessable("cart.payment_method",
                "A payment method is required");
        }
        String method = paymentMethod.trim().toUpperCase(Locale.ROOT);
        List<PaymentOption> offered = availableFor(storeId, websiteId, websiteMarketId);

        // The legacy value means "some prepaid method", so it is satisfied by any
        // prepaid option the market offers rather than by a method named PREPAID.
        boolean eligible = LEGACY_PREPAID.equals(method)
            ? offered.stream().anyMatch(PaymentOption::prepaid)
            : offered.stream().anyMatch(o -> o.method().equals(method));

        if (!eligible) {
            throw BusinessException.unprocessable("cart.payment_method_unavailable",
                "%s is not available here. Available: %s".formatted(method,
                    offered.stream().map(PaymentOption::method).toList()));
        }
    }

    /** Whether this market has stated an opinion at all, enabled or not. */
    private boolean hasPaymentOverride(UUID websiteMarketId) {
        Long rows = jdbc.queryForObject(
            "SELECT count(*) FROM website_market_payment_option WHERE website_market_id = ?",
            Long.class, websiteMarketId);
        return rows != null && rows > 0;
    }

    /** The market's own override set, enabled rows only. */
    private List<PaymentOption> configuredOptions(UUID storeId, UUID websiteId,
                                                  UUID websiteMarketId) {
        return jdbc.query("""
            SELECT o.method, m.prepaid, o.display_order, o.merchant_account_id
              FROM website_market_payment_option o
              JOIN payment_method m ON m.code = o.method
             WHERE o.website_market_id = ? AND o.enabled
             ORDER BY o.display_order, o.method
            """,
            (rs, n) -> new PaymentOption(rs.getString("method"), rs.getBoolean("prepaid"),
                true, null, rs.getInt("display_order"),
                rs.getObject("merchant_account_id", UUID.class)),
            websiteMarketId).stream()
            .filter(option -> option.prepaid()
                ? hasRoutableAccount(storeId, websiteId, websiteMarketId, option.method(),
                    option.merchantAccountId())
                : "COD".equals(option.method()) && codEnabled(storeId, websiteId))
            .toList();
    }

    /**
     * What is possible before any market restricts it.
     *
     * <p>Derived rather than configured, because the two halves are already
     * recorded elsewhere and a third copy would be a third thing to keep in
     * step:
     *
     * <ul>
     *   <li>COD is a store policy ({@code store.cod_enabled}).</li>
     *   <li>Prepaid methods need a gateway, so they are possible only where the
     *       market — or the website it inherits from — has an enabled merchant
     *       account. A market with no account cannot take a card however many
     *       methods someone lists.</li>
     * </ul>
     */
    private List<PaymentOption> storeCapability(UUID storeId, UUID websiteId,
                                                UUID websiteMarketId) {
        List<PaymentOption> options = new ArrayList<>();

        if (codEnabled(storeId, websiteId)) {
            options.add(new PaymentOption("COD", false, true, null, 0, null));
        }
        int order = 1;
        for (KnownMethod method : prepaidMethods()) {
            if (hasRoutableAccount(storeId, websiteId, websiteMarketId, method.code(), null)) {
                options.add(new PaymentOption(method.code(), true, true, null, order++, null));
            }
        }
        return List.copyOf(options);
    }

    private List<KnownMethod> prepaidMethods() {
        return jdbc.query(
            "SELECT code, prepaid FROM payment_method WHERE prepaid ORDER BY code",
            (rs, n) -> new KnownMethod(rs.getString("code"), rs.getBoolean("prepaid")));
    }

    private boolean codEnabled(UUID storeId, UUID websiteId) {
        // The store owns the COD policy. Resolved through the website only when
        // the caller has no store id of its own.
        Boolean enabled = storeId != null
            ? jdbc.query("SELECT cod_enabled FROM store WHERE id = ?",
                (rs, n) -> rs.getBoolean(1), storeId).stream().findFirst().orElse(false)
            : jdbc.query("""
                SELECT s.cod_enabled FROM website w JOIN store s ON s.id = w.store_id
                 WHERE w.id = ?
                """, (rs, n) -> rs.getBoolean(1), websiteId).stream().findFirst().orElse(false);
        return Boolean.TRUE.equals(enabled);
    }

    /**
     * Whether prepaid methods are possible here.
     *
     * <p>The three-state rule again, applied to gateway reach: the market's own
     * rows when it has any, else the website's, else <b>unrestricted</b>.
     *
     * <p>That last branch is the important one. Treating "no merchant account
     * configured anywhere" as "cannot take prepaid" would read absence of
     * configuration as a restriction — and every store that has always taken
     * online payment without a {@code merchant_account} row (the stub gateway,
     * every deployment that settles elsewhere) would stop being able to place an
     * order. Enforcement must apply what somebody configured, not what nobody
     * did.
     */
    private boolean hasRoutableAccount(UUID storeId, UUID websiteId, UUID websiteMarketId,
                                       String method, UUID pinnedAccountId) {
        String scopeJoin = "";
        Object scopeId = null;
        if (websiteMarketId != null && countRows(
                "SELECT count(*) FROM website_market_payment_method WHERE website_market_id = ?",
                websiteMarketId) > 0) {
            scopeJoin = " JOIN website_market_payment_method scope"
                + " ON scope.merchant_account_id = ma.id"
                + " AND scope.website_market_id = ? AND scope.enabled";
            scopeId = websiteMarketId;
        } else if (websiteId != null && countRows(
                "SELECT count(*) FROM website_payment_method WHERE website_id = ?",
                websiteId) > 0) {
            scopeJoin = " JOIN website_payment_method scope"
                + " ON scope.merchant_account_id = ma.id"
                + " AND scope.website_id = ? AND scope.enabled";
            scopeId = websiteId;
        }

        String sql = "SELECT count(*) FROM store_merchant_account sma"
            + " JOIN merchant_account ma ON ma.id = sma.merchant_account_id"
            + scopeJoin
            + " WHERE sma.store_id = ? AND sma.active AND ma.active"
            + " AND (sma.method_types IS NULL OR ? = ANY(sma.method_types))"
            + " AND (CAST(? AS uuid) IS NULL OR ma.id = CAST(? AS uuid))";
        Long count = scopeId == null
            ? jdbc.queryForObject(sql, Long.class, storeId, method, pinnedAccountId, pinnedAccountId)
            : jdbc.queryForObject(sql, Long.class, scopeId, storeId, method,
                pinnedAccountId, pinnedAccountId);
        return count != null && count > 0;
    }

    private long countRows(String sql, UUID id) {
        Long n = jdbc.queryForObject(sql, Long.class, id);
        return n == null ? 0 : n;
    }

    /** The account a method is pinned to, when the market pinned one. */
    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> routedAccount(UUID storeId, UUID websiteId, UUID websiteMarketId,
                                        String method) {
        if (websiteMarketId == null || method == null) return Optional.empty();
        return jdbc.query("""
            SELECT merchant_account_id FROM website_market_payment_option
             WHERE website_market_id = ? AND method = ? AND enabled
            """, (rs, n) -> rs.getObject(1, UUID.class),
            websiteMarketId, method.toUpperCase(Locale.ROOT))
            .stream().filter(java.util.Objects::nonNull)
            .filter(id -> hasRoutableAccount(storeId, websiteId, websiteMarketId,
                method.toUpperCase(Locale.ROOT), id))
            .findFirst();
    }
}
