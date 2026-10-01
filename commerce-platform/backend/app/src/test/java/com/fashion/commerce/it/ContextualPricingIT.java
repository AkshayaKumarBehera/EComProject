package com.fashion.commerce.it;

import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.pricing.domain.PriceList;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceListRepository;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class ContextualPricingIT extends AbstractIntegrationTest {
    @Autowired PriceListAdminService priceLists;
    @Autowired PriceListRepository listRows;
    @Autowired PriceRowRepository entries;
    @Autowired PricingService pricing;
    @Autowired BulkPricingService bulkPricing;
    @Autowired FxPriceGenerationService fxGeneration;
    @Autowired PriceMaintenanceService maintenance;
    @Autowired PriceRuleAdminService priceRules;
    @Autowired PriceOverrideAdminService priceOverrides;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;

    UUID store;
    UUID market;
    UUID product;
    UUID sku;
    UUID organization;

    @BeforeEach
    void world() {
        store = fixtures.store("CONTEXT-STORE");
        product = fixtures.product("SHIRT-BLUE");
        sku = fixtures.variant(product, "SHIRT-BLUE-M");
        market = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('USA', 'USA', 'ACTIVE', 'US', 'NONE', 'us') RETURNING id
            """, UUID.class);
        organization = jdbc.queryForObject("""
            INSERT INTO organization (code, name) VALUES ('ACME', 'ACME') RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO currency (code, display_digits) VALUES ('USD', 2) ON CONFLICT DO NOTHING");
    }

    /**
     * The architecture claim, stated as a test.
     *
     * <p>One market price, three reusable rules and one negotiated exception —
     * five rows in total — price an entire catalogue for four different kinds of
     * buyer. The model this replaced needed a row per customer per SKU to say
     * the same thing, and could not say it at all for a SKU launched tomorrow.
     */
    @Test
    void customer_pricing_is_derived_from_rules_and_never_leaks_across_buyers() {
        UUID retail = activeList(command("USA-RETAIL", "MARKET", 10));
        price(retail, "59", 1, null);

        UUID contract = jdbc.queryForObject("""
            INSERT INTO b2b_contract
              (code, name, organization_id, market_id, currency, status, valid_from)
            VALUES ('ACME-2026', 'ACME 2026', ?, ?, 'USD', 'ACTIVE', now()) RETURNING id
            """, UUID.class, organization, market);

        // Not one row per SKU: one row for everything ACME buys.
        activeRule(rule("ACME-ALL", RuleScopeType.ORGANIZATION, organization,
            RuleTargetType.ALL_PRODUCTS, null, PriceAdjustmentType.PERCENT_DISCOUNT, "20")
            .build());

        // Quantity tiers hang off the contract, not off the catalogue: three
        // bands cover every product the contract entitles ACME to.
        activeRule(rule("ACME-CONTRACT", RuleScopeType.CONTRACT, contract,
            RuleTargetType.ALL_PRODUCTS, null, PriceAdjustmentType.PERCENT_DISCOUNT, "20")
            .tiers(List.of(
                tier(1, 49, "20"), tier(50, 99, "25"), tier(100, null, "30")))
            .build());

        assertThat(resolve(context(null, null, null), 1))
            .as("a retail shopper sees the published market price and nothing else")
            .isEqualByComparingTo("59");
        assertThat(resolve(context(null, organization, null), 1))
            .as("ACME without a contract gets its organization rule: 59 less 20%")
            .isEqualByComparingTo("47.20");
        assertThat(resolve(context(null, organization, contract), 1))
            .isEqualByComparingTo("47.20");
        assertThat(resolve(context(null, organization, contract), 50))
            .as("the 50-99 band, from one tier row covering the whole catalogue")
            .isEqualByComparingTo("44.25");
        assertThat(resolve(context(null, organization, contract), 100))
            .isEqualByComparingTo("41.30");

        UUID otherOrganization = jdbc.queryForObject(
            "INSERT INTO organization (code, name) VALUES ('OTHER', 'Other') RETURNING id", UUID.class);
        assertThat(resolve(context(null, otherOrganization, null), 1))
            .as("another organization receives the ordinary market price, never ACME's")
            .isEqualByComparingTo("59");
    }

    /**
     * A negotiated price beats every percentage, and is the only thing stored
     * per SKU. Thirty of these is a real contract; fifty thousand would mean the
     * rules above were not being used.
     */
    @Test
    void a_negotiated_override_outranks_every_rule_and_blocks_further_discounting() {
        UUID retail = activeList(command("USA-RETAIL", "MARKET", 10));
        price(retail, "59", 1, null);
        activeRule(rule("ACME-ALL", RuleScopeType.ORGANIZATION, organization,
            RuleTargetType.ALL_PRODUCTS, null, PriceAdjustmentType.PERCENT_DISCOUNT, "20").build());

        priceOverrides.create(new PriceOverrideCommand(RuleScopeType.ORGANIZATION, organization,
            sku, "USD", new BigDecimal("39"), new BigDecimal("69"), null, null,
            "Negotiated 2026-03", 0, null, null), "merchant@example.com");

        ContextualPrice resolved = pricing.resolvePrice(context(null, organization, null),
            PriceRequest.sku(sku, product, BigDecimal.ONE)).orElseThrow();

        assertThat(resolved.sellingPrice().amount()).isEqualByComparingTo("39");
        assertThat(resolved.listPrice().amount()).isEqualByComparingTo("69");
        assertThat(resolved.promotionPolicy())
            .as("a price two parties agreed on is the whole deal; a voucher must not stack on it")
            .isEqualTo(PromotionPolicy.NO_PROMOTIONS);
        assertThat(resolved.adjustments()).singleElement()
            .satisfies(step -> assertThat(step.overrideId()).isNotNull());

        assertThat(resolve(context(null, null, null), 1))
            .as("the override is ACME's; a retail shopper still pays list")
            .isEqualByComparingTo("59");
    }

    /** Rules do not silently multiply. This is the compounding case, refused. */
    @Test
    void overlapping_rules_select_a_winner_rather_than_compounding() {
        UUID retail = activeList(command("USA-RETAIL", "MARKET", 10));
        price(retail, "100", 1, null);
        UUID gold = fixtures.segment("GOLD_B2B");

        activeRule(rule("B2B-GENERIC", RuleScopeType.CUSTOMER_GROUP, gold,
            RuleTargetType.ALL_PRODUCTS, null, PriceAdjustmentType.PERCENT_DISCOUNT, "10").build());
        activeRule(rule("ACME-ORG", RuleScopeType.ORGANIZATION, organization,
            RuleTargetType.ALL_PRODUCTS, null, PriceAdjustmentType.PERCENT_DISCOUNT, "20").build());

        PricingContext context = new PricingContext(store, null, null, market, "US", "USD", null,
            null, CustomerPriceType.B2B, Set.of(gold), organization, Set.of(), null,
            Instant.now(), false);

        assertThat(pricing.resolvePrice(context, PriceRequest.sku(sku, product, BigDecimal.ONE))
                .orElseThrow().sellingPrice().amount())
            .as("the narrower scope wins outright: 80, not 100 x 0.9 x 0.8 = 72")
            .isEqualByComparingTo("80");
    }

    /** One CATEGORY rule reaches every product in the category, and its children. */
    @Test
    void a_category_rule_prices_products_it_was_never_told_about() {
        UUID retail = activeList(command("USA-RETAIL", "MARKET", 10));
        price(retail, "59", 1, null);

        UUID shirts = category("SHIRTS");
        UUID formalShirts = category("FORMAL-SHIRTS");
        jdbc.update("INSERT INTO category_parent (category_id, parent_id) VALUES (?, ?)",
            formalShirts, shirts);
        jdbc.update("INSERT INTO product_category (product_id, category_id) VALUES (?, ?)",
            product, formalShirts);

        activeRule(rule("ACME-SHIRTS", RuleScopeType.ORGANIZATION, organization,
            RuleTargetType.CATEGORY, shirts, PriceAdjustmentType.PERCENT_DISCOUNT, "25").build());

        assertThat(resolve(context(null, organization, null), 1))
            .as("the product is in FORMAL-SHIRTS; the rule names its parent SHIRTS")
            .isEqualByComparingTo("44.25");
    }

    @Test
    void bulk_resolution_returns_contextual_prices_without_per_sku_service_calls() {
        UUID retail = activeList(command("USA-RETAIL", "MARKET", 10));
        UUID secondProduct = fixtures.product("SHIRT-WHITE");
        UUID secondSku = fixtures.variant(secondProduct, "SHIRT-WHITE-L");
        price(retail, sku, "59", 1, null);
        price(retail, secondSku, "69", 1, null);

        var resolved = bulkPricing.resolvePrices(context(null, null, null), List.of(
            PriceRequest.sku(sku, product, BigDecimal.ONE),
            PriceRequest.sku(secondSku, secondProduct, BigDecimal.ONE)));

        assertThat(resolved).hasSize(2);
        assertThat(resolved.get(sku).sellingPrice().amount()).isEqualByComparingTo("59");
        assertThat(resolved.get(secondSku).sellingPrice().amount()).isEqualByComparingTo("69");
    }

    @Test
    void fx_generation_is_rounded_traceable_and_does_not_replace_a_merchant_override() {
        jdbc.update("INSERT INTO currency (code, display_digits) VALUES ('INR', 2) ON CONFLICT DO NOTHING");
        UUID india = activeList(new PriceListCommand("INDIA-BASE", "India Base", store, null,
            null, "INR", "STANDARD", PromotionPolicy.ALLOW_PROMOTIONS, 1, false, null, null));
        UUID usa = activeList(command("USA-FX", "FX_FALLBACK", 1));
        UUID source = tx.execute(status -> entries.save(PriceRow.forVariant(sku, "INR", new BigDecimal("3499"))
            .inList(listRows.findById(india).orElseThrow())).getId());

        UUID rateId = jdbc.queryForObject("""
            INSERT INTO fx_rate (base_currency, target_currency, rate, provider, rate_timestamp,
                                 valid_from, status)
            VALUES ('INR', 'USD', 0.01179, 'TEST', now(), now() - interval '1 minute', 'ACTIVE')
            RETURNING id
            """, UUID.class);
        jdbc.update("""
            INSERT INTO price_rounding_rule
              (code, currency, market_id, strategy, rounding_mode, decimal_places, priority, status)
            VALUES ('USD-END-99', 'USD', ?, 'END_99', 'HALF_UP', 2, 10, 'ACTIVE')
            """, market);

        FxPriceGenerationService.Preview preview = fxGeneration.preview(source, usa, Instant.now());
        assertThat(preview.fxRateId()).isEqualTo(rateId);
        // 3499 x 0.01179 = 41.25321, which sits nearer 40.99 than 41.99.
        // END_99 takes the closer ending rather than the one above, so a
        // converted price stays close to the figure the rate produced.
        assertThat(preview.suggestedPrice()).isEqualByComparingTo("40.99");

        UUID generated = fxGeneration.generate(source, usa, Instant.now(), false);
        PriceRow generatedRow = entries.findById(generated).orElseThrow();
        assertThat(generatedRow.getPriceSource()).isEqualTo(PriceSource.FX_DERIVED);
        assertThat(generatedRow.getBasePriceEntryId()).isEqualTo(source);

        tx.executeWithoutResult(status -> entries.findById(generated).orElseThrow()
            .reprice(new BigDecimal("59"), null, "merchant@example.com"));
        assertThatThrownBy(() -> fxGeneration.generate(source, usa, Instant.now(), true))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("will not be replaced");
    }

    @Test
    void contextual_entry_write_validates_tiers_and_resolves_from_the_named_list() {
        UUID retail = activeList(command("USA-WRITE", "MARKET", 10));

        UUID entryId = maintenance.createEntry(new PriceMaintenanceService.PriceEntryCommand(
            retail, sku, null, 1, 49, new BigDecimal("69"), new BigDecimal("59"),
            PriceSource.MANUAL, null, null), "merchant@example.com");

        assertThat(maintenance.listForPriceList(retail)).singleElement().satisfies(entry -> {
            assertThat(entry.id()).isEqualTo(entryId);
            assertThat(entry.listPrice()).isEqualByComparingTo("69");
            assertThat(entry.sellingPrice()).isEqualByComparingTo("59");
            assertThat(entry.source()).isEqualTo(PriceSource.MANUAL);
        });
        assertThat(resolve(context(null, null, null), 1))
            .isEqualByComparingTo("59");

        assertThatThrownBy(() -> maintenance.createEntry(
            new PriceMaintenanceService.PriceEntryCommand(retail, sku, null, 25, 60,
                new BigDecimal("65"), new BigDecimal("55"), PriceSource.CONTRACT,
                null, null), "merchant@example.com"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("quantity tier");
    }

    @Test
    void fx_generation_protects_manual_entries_even_in_a_draft_list() {
        UUID sourceList = activeList(new PriceListCommand("INR-SOURCE", "Source", store, null,
            null, "INR", "STANDARD", PromotionPolicy.ALLOW_PROMOTIONS, 1, false, null, null));
        UUID source = tx.execute(status -> entries.save(PriceRow.forVariant(sku, "INR", new BigDecimal("3499"))
            .inList(listRows.findById(sourceList).orElseThrow())).getId());
        UUID target = priceLists.create(command("DRAFT-USD", "MARKET", 1), "merchant@example.com");
        price(target, "59", 1, null);
        jdbc.update("""
            INSERT INTO fx_rate(base_currency, target_currency, rate, provider, rate_timestamp, valid_from)
            VALUES ('INR', 'USD', 0.01179, 'TEST', now(), now() - interval '1 minute')
            """);
        assertThat(fxGeneration.preview(source, target, Instant.now()).protectedManualPrice()).isTrue();
        assertThatThrownBy(() -> fxGeneration.generate(source, target, Instant.now(), true))
            .isInstanceOf(BusinessException.class).hasMessageContaining("will not be replaced");
        assertThat(maintenance.listForPriceList(target)).singleElement()
            .satisfies(entry -> assertThat(entry.sellingPrice()).isEqualByComparingTo("59"));
    }

    @Test
    void list_status_returns_the_committed_version_and_rejects_stale_edits() {
        UUID id = priceLists.create(command("VERSIONED", "MARKET", 1), "merchant@example.com");
        var draft = priceLists.get(id);
        var active = priceLists.changeStatus(id, draft.version(), "ACTIVE", "merchant@example.com");
        assertThat(active.version()).isGreaterThan(draft.version());
        assertThatThrownBy(() -> priceLists.changeStatus(id, draft.version(), "INACTIVE", "merchant@example.com"))
            .isInstanceOf(BusinessException.class).hasMessageContaining("changed by another user");
        var inactive = priceLists.changeStatus(id, active.version(), "INACTIVE", "merchant@example.com");
        assertThat(inactive.status()).isEqualTo("INACTIVE");
    }

    private PriceListCommand command(String code, String priceType, int priority) {
        return new PriceListCommand(code, code, store, null, market, "USD", priceType,
            PromotionPolicy.ALLOW_PROMOTIONS, priority, false, null, null);
    }

    private RuleBuilder rule(String code, RuleScopeType scopeType, UUID scopeId,
                             RuleTargetType targetType, UUID targetId,
                             PriceAdjustmentType adjustmentType, String value) {
        return new RuleBuilder(code, scopeType, scopeId, targetType, targetId, adjustmentType,
            new BigDecimal(value));
    }

    private static PriceRuleCommand.Tier tier(int min, Integer max, String percent) {
        return new PriceRuleCommand.Tier(min, max, PriceAdjustmentType.PERCENT_DISCOUNT,
            new BigDecimal(percent), 0, null, null);
    }

    /** Keeps the twenty-field command out of every test that writes one rule. */
    private final class RuleBuilder {
        private final String code;
        private final RuleScopeType scopeType;
        private final UUID scopeId;
        private final RuleTargetType targetType;
        private final UUID targetId;
        private final PriceAdjustmentType adjustmentType;
        private final BigDecimal adjustmentValue;
        private List<PriceRuleCommand.Tier> tiers = List.of();
        private StackingPolicy stacking = StackingPolicy.EXCLUSIVE;

        private RuleBuilder(String code, RuleScopeType scopeType, UUID scopeId,
                            RuleTargetType targetType, UUID targetId,
                            PriceAdjustmentType adjustmentType, BigDecimal adjustmentValue) {
            this.code = code; this.scopeType = scopeType; this.scopeId = scopeId;
            this.targetType = targetType; this.targetId = targetId;
            this.adjustmentType = adjustmentType; this.adjustmentValue = adjustmentValue;
        }

        RuleBuilder tiers(List<PriceRuleCommand.Tier> tiers) { this.tiers = tiers; return this; }
        RuleBuilder stacking(StackingPolicy policy) { this.stacking = policy; return this; }

        PriceRuleCommand build() {
            return new PriceRuleCommand(code, code, null, scopeType, scopeId, targetType, targetId,
                adjustmentType, adjustmentValue, "USD", market, null, null, 0, stacking, null,
                PromotionPolicy.ALLOW_PROMOTIONS, null, null, tiers);
        }
    }

    private UUID category(String code) {
        return jdbc.queryForObject(
            "INSERT INTO category (code, status) VALUES (?, 'ACTIVE') RETURNING id", UUID.class, code);
    }

    private UUID activeRule(PriceRuleCommand command) {
        UUID id = priceRules.create(command, "merchant@example.com");
        priceRules.changeStatus(id, priceRules.get(id).version(), "ACTIVE", "merchant@example.com");
        return id;
    }

    private UUID activeList(PriceListCommand command) {
        UUID id = priceLists.create(command, "test@example.com");
        PriceListAdminService.PriceListView draft = priceLists.get(id);
        priceLists.changeStatus(id, draft.version(), "ACTIVE", "test@example.com");
        return id;
    }

    private void price(UUID listId, String amount, int min, Integer max) {
        price(listId, sku, amount, min, max);
    }

    private void price(UUID listId, UUID targetSku, String amount, int min, Integer max) {
        tx.executeWithoutResult(status -> entries.save(PriceRow.forVariant(targetSku, "USD", new BigDecimal(amount))
            .inList(listRows.findById(listId).orElseThrow()).minQty(min).maxQty(max)));
    }

    private PricingContext context(UUID customer, UUID org, UUID contract) {
        return new PricingContext(store, null, null, market, "US", "USD", null, customer,
            org == null ? CustomerPriceType.B2C : CustomerPriceType.B2B, Set.of(), org,
            Set.of(), contract, Instant.now(), false);
    }

    private BigDecimal resolve(PricingContext context, int quantity) {
        return pricing.resolvePrice(context,
                PriceRequest.sku(sku, product, BigDecimal.valueOf(quantity)))
            .orElseThrow().sellingPrice().amount();
    }
}
