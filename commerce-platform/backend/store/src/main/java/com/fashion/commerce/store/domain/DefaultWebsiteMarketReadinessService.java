package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver.EffectiveConfiguration;
import com.fashion.commerce.store.api.WebsiteMarketReadinessService;
import com.fashion.commerce.store.api.PaymentEligibilityService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
class DefaultWebsiteMarketReadinessService implements WebsiteMarketReadinessService {

    private final EffectiveCommerceConfigurationResolver configuration;
    private final PaymentEligibilityService paymentEligibility;
    private final JdbcTemplate jdbc;

    DefaultWebsiteMarketReadinessService(EffectiveCommerceConfigurationResolver configuration,
                                         PaymentEligibilityService paymentEligibility,
                                         JdbcTemplate jdbc) {
        this.configuration = configuration;
        this.paymentEligibility = paymentEligibility;
        this.jdbc = jdbc;
    }

    /** One row of the lifecycle state the checks read. */
    private record Subject(UUID websiteId, UUID storeId, UUID marketId, String marketCode,
                           String websiteStatus, String marketStatus, String websiteMarketStatus,
                           String taxRegime, String defaultCountry) {}

    @Override
    @Transactional(readOnly = true)
    public ReadinessReport evaluate(UUID websiteMarketId) {
        Subject subject = load(websiteMarketId);
        List<ReadinessIssue> issues = new ArrayList<>();

        if (!"ACTIVE".equals(subject.marketStatus())) {
            issues.add(blocker("market.active",
                "The assigned Market is " + subject.marketStatus()));
        }
        // The website is a warning rather than a blocker: a market can be made
        // ready while its website is still being built, and requiring the parent
        // to be live first is the ordering §35 warns against.
        if (!"ACTIVE".equals(subject.websiteStatus())) {
            issues.add(warning("website.active",
                "The Website is " + subject.websiteStatus() + "; the market cannot serve traffic until it is active"));
        }

        checkCountries(websiteMarketId, subject, issues);
        checkResolvedConfiguration(websiteMarketId, subject, issues);
        checkCommerceMethods(websiteMarketId, subject, issues);
        checkInventorySource(websiteMarketId, subject, issues);
        checkTax(subject, issues);
        checkAssortment(subject, issues);

        boolean ready = issues.stream().noneMatch(i -> i.severity() == Severity.BLOCKER);
        return new ReadinessReport(websiteMarketId, subject.marketCode(), ready, List.copyOf(issues));
    }

    /**
     * A market with no country cannot resolve a destination, and tax follows the
     * destination — so this is a blocker rather than a warning.
     */
    private void checkCountries(UUID websiteMarketId, Subject subject, List<ReadinessIssue> issues) {
        Long countries = jdbc.queryForObject("""
            SELECT count(*) FROM market_country mc
              JOIN website_market wm ON wm.market_id = mc.market_id
             WHERE wm.id = ?
            """, Long.class, websiteMarketId);
        if (countries == null || countries == 0) {
            issues.add(blocker("market.countries", "The Market covers no countries"));
            return;
        }
        Long defaults = jdbc.queryForObject("""
            SELECT count(*) FROM market_country mc
              JOIN website_market wm ON wm.market_id = mc.market_id
             WHERE wm.id = ? AND mc.is_default
            """, Long.class, websiteMarketId);
        if (defaults == null || defaults == 0) {
            // A blocker, not a warning. Tax follows the destination and the
            // destination follows the default country, so a market without one
            // picks its first country by alphabetical accident — and that
            // accident decides what a shopper is charged.
            issues.add(blocker("market.default_country", "The Market has no default country"));
        } else if (subject.defaultCountry() != null && !coversDefaultCountry(subject)) {
            issues.add(blocker("market.default_country_unsupported",
                "The Market's default country " + subject.defaultCountry()
                    + " is not among the countries it covers"));
        }
    }

    /** The declared default country must actually be one the market covers. */
    private boolean coversDefaultCountry(Subject subject) {
        return count("SELECT count(*) FROM market_country WHERE market_id = ? AND country_code = ?",
            subject.marketId(), subject.defaultCountry()) > 0;
    }

    /**
     * Somewhere to ship from.
     *
     * <p>A blocker: a market sourcing from no warehouse cannot promise stock, so
     * every line of every basket there is unfulfillable. Honours the same
     * three-state override rule as payment and delivery.
     */
    private void checkInventorySource(UUID websiteMarketId, Subject subject,
                                      List<ReadinessIssue> issues) {
        long overrides = count(
            "SELECT count(*) FROM website_market_warehouse WHERE website_market_id = ?",
            websiteMarketId);
        long usable = overrides > 0
            ? count("SELECT count(*) FROM website_market_warehouse"
                  + " WHERE website_market_id = ? AND enabled", websiteMarketId)
            : count("SELECT count(*) FROM store_warehouse sw"
                  + " JOIN warehouse w ON w.id = sw.warehouse_id"
                  + " WHERE sw.store_id = ? AND w.active", subject.storeId());
        if (usable == 0) {
            issues.add(blocker("market.inventory_source",
                "No warehouse sources stock for this market"));
        }
    }

    /**
     * Tax, but only where the market says it charges any.
     *
     * <p>A <em>conditional</em> blocker: {@code tax_regime = 'NONE'} is a
     * legitimate configuration, and demanding rates for it would block markets
     * that correctly charge nothing.
     */
    private void checkTax(Subject subject, List<ReadinessIssue> issues) {
        if (subject.taxRegime() == null || "NONE".equals(subject.taxRegime())) return;
        if (subject.defaultCountry() == null) return;   // already blocked above
        if (count("SELECT count(*) FROM tax_rate WHERE country = ?", subject.defaultCountry()) == 0) {
            issues.add(blocker("market.tax",
                "Tax regime " + subject.taxRegime() + " is configured but no tax rate exists for "
                    + subject.defaultCountry()));
        }
    }

    /**
     * Something to sell.
     *
     * <p>A warning rather than a blocker: a store mid-setup has no products yet,
     * and refusing to activate its market would force an ordering — products
     * before markets — that nothing else in this platform requires.
     */
    private void checkAssortment(Subject subject, List<ReadinessIssue> issues) {
        long sellable = count("SELECT count(*) FROM product_store ps"
            + " JOIN product p ON p.id = ps.product_id"
            + " WHERE ps.store_id = ? AND p.status = 'ACTIVE'", subject.storeId());
        if (sellable == 0) {
            issues.add(warning("market.assortment",
                "No active product is assigned to this store yet"));
        }
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    /**
     * Runs the real resolver rather than re-checking its inputs.
     *
     * <p>Duplicating the chain here would let readiness pass while resolution
     * fails — two implementations of the same rule disagreeing is worse than
     * either being wrong, because the report says everything is fine.
     */
    private void checkResolvedConfiguration(UUID websiteMarketId, Subject subject,
                                            List<ReadinessIssue> issues) {
        EffectiveConfiguration effective = configuration.resolveForConfiguration(websiteMarketId);
        checkPricing(subject, effective, issues);

        // Inspected, not caught. The diagnostic resolver describes a broken
        // market rather than throwing, which is what lets this report say which
        // setting is missing instead of relaying one exception message.
        if (effective.supportedCurrencies().isEmpty()) {
            issues.add(blocker("market.currency", "No currency is offered at any level"));
        }
        if (effective.supportedLanguages().isEmpty()) {
            issues.add(blocker("market.language", "No language is offered at any level"));
        }
        checkMarketOwnCurrency(websiteMarketId, effective, issues);
        checkExplicitDefaultCurrency(websiteMarketId, issues);
    }

    /**
     * A price a shopper here could actually be shown.
     *
     * <p>A blocker: a market whose currency has no price row anywhere in its
     * store shows an empty catalogue, or falls through to another currency's
     * figure. Either way the first thing a customer sees is wrong.
     *
     * <p>Skipped when the currency itself is missing — that is already a blocker,
     * and reporting both says the same thing twice.
     */
    private void checkPricing(Subject subject, EffectiveConfiguration effective,
                              List<ReadinessIssue> issues) {
        String currency = effective.currency().value();
        if (currency == null) return;
        long priced = count("SELECT count(*) FROM price_row pr"
            + " JOIN product_variant pv ON pv.id = pr.variant_id"
            + " JOIN product_store ps ON ps.product_id = pv.product_id AND ps.store_id = ?"
            + " WHERE pr.currency = ?", subject.storeId(), currency);
        if (priced == 0) {
            issues.add(blocker("market.pricing",
                "No product is priced in " + currency + " for this store"));
        }
    }

    /**
     * An explicitly chosen default currency must be one this market enables.
     *
     * <p>Lives here rather than in the activation path it came from. Activation
     * used to run its own copy of this rule, which meant the back office could
     * report a market ready and then refuse to activate it — two implementations
     * of "is this market usable" disagreeing in front of an operator.
     */
    private void checkExplicitDefaultCurrency(UUID websiteMarketId, List<ReadinessIssue> issues) {
        // Indexed access, not findFirst(): default_currency is nullable, so the
        // mapped element is legitimately null and Optional.of would throw on the
        // very rows this check exists to skip.
        List<String> rows = jdbc.query(
            "SELECT default_currency FROM website_market WHERE id = ?",
            (rs, n) -> rs.getString(1), websiteMarketId);
        String explicit = rows.isEmpty() ? null : rows.get(0);
        if (explicit == null) return;

        if (count("SELECT count(*) FROM website_market_currency WHERE website_market_id = ?",
                websiteMarketId) == 0) {
            return;   // no override set: nothing for the chosen value to contradict
        }

        if (count("SELECT count(*) FROM website_market_currency"
                + " WHERE website_market_id = ? AND currency = ? AND enabled",
                websiteMarketId, explicit) == 0) {
            issues.add(blocker("website_market.default_currency_unsupported",
                "The chosen default currency " + explicit + " is not enabled for this market"));
        }
    }

    /**
     * A Market that declares a currency this WebsiteMarket cannot offer.
     *
     * <p>The subset rule means the Market cannot simply impose it: a child
     * narrows its parent and never widens it, so a market assigned to a website
     * that trades only in INR is quoted in INR whatever its own record says.
     * Nothing is mispriced by that — but nothing reports it either, and the
     * operator who set up "Gulf, AED" has no way to discover that shoppers there
     * see rupees. That silence is what this check exists to break.
     *
     * <p>A warning, not a blocker. Trading a Gulf market in INR is a legitimate
     * decision; trading it in INR <em>by accident</em> is the problem, and the
     * difference between the two is something only the operator knows.
     */
    private void checkMarketOwnCurrency(UUID websiteMarketId, EffectiveConfiguration effective,
                                        List<ReadinessIssue> issues) {
        String declared = jdbc.query("""
            SELECT m.default_currency
              FROM website_market wm JOIN market m ON m.id = wm.market_id
             WHERE wm.id = ?
            """, (rs, n) -> rs.getString(1), websiteMarketId).stream().findFirst().orElse(null);

        if (declared == null || declared.isBlank()) return;
        boolean offered = effective.supportedCurrencies().stream()
            .anyMatch(currency -> currency.equalsIgnoreCase(declared));
        if (offered) return;

        issues.add(warning("market.currency_mismatch",
            "The Market's own currency " + declared + " is not offered here, so shoppers are quoted "
                + effective.currency().value() + ". Add " + declared
                + " to this market's currencies, or to the website's."));
    }

    /**
     * Payment and delivery are blockers: a market that resolves neither cannot
     * take money or move goods, which is not a market that can trade.
     */
    private void checkCommerceMethods(UUID websiteMarketId, Subject subject,
                                      List<ReadinessIssue> issues) {
        if (paymentEligibility.availableFor(subject.storeId(), subject.websiteId(),
                websiteMarketId).isEmpty()) {
            issues.add(blocker("market.payment", "No payment method is available in this market"));
        }
        if (effectiveCount("website_market_delivery_method", "delivery_mode_id",
                "website_delivery_method", websiteMarketId, subject.websiteId()) == 0) {
            issues.add(blocker("market.delivery", "No delivery method is available in this market"));
        }
    }

    /**
     * How many of something this market actually offers, honouring inheritance:
     * its own enabled rows when it has any, the website's otherwise.
     */
    private long effectiveCount(String overrideTable, String targetColumn, String websiteTable,
                                UUID websiteMarketId, UUID websiteId) {
        Long overrides = jdbc.queryForObject(
            "SELECT count(*) FROM " + overrideTable + " WHERE website_market_id = ?",
            Long.class, websiteMarketId);
        if (overrides != null && overrides > 0) {
            Long enabled = jdbc.queryForObject(
                "SELECT count(*) FROM " + overrideTable + " WHERE website_market_id = ? AND enabled",
                Long.class, websiteMarketId);
            return enabled == null ? 0 : enabled;
        }
        Long inherited = jdbc.queryForObject(
            "SELECT count(*) FROM " + websiteTable + " WHERE website_id = ? AND enabled",
            Long.class, websiteId);
        return inherited == null ? 0 : inherited;
    }

    private static ReadinessIssue blocker(String check, String detail) {
        return new ReadinessIssue(check, Severity.BLOCKER, detail);
    }

    private static ReadinessIssue warning(String check, String detail) {
        return new ReadinessIssue(check, Severity.WARNING, detail);
    }

    private Subject load(UUID websiteMarketId) {
        return jdbc.query("""
            SELECT w.id AS website_id, w.store_id, m.id AS market_id, m.code AS market_code,
                   w.status AS website_status, m.status AS market_status, wm.status AS wm_status,
                   m.tax_regime, m.country AS default_country
              FROM website_market wm
              JOIN website w ON w.id = wm.website_id
              JOIN market  m ON m.id = wm.market_id
             WHERE wm.id = ?
            """,
            (rs, n) -> new Subject(rs.getObject("website_id", UUID.class),
                rs.getObject("store_id", UUID.class), rs.getObject("market_id", UUID.class),
                rs.getString("market_code"), rs.getString("website_status"),
                rs.getString("market_status"), rs.getString("wm_status"),
                rs.getString("tax_regime"), rs.getString("default_country")),
            websiteMarketId).stream().findFirst()
            .orElseThrow(() -> BusinessException.notFound("WebsiteMarket", websiteMarketId.toString()));
    }
}
