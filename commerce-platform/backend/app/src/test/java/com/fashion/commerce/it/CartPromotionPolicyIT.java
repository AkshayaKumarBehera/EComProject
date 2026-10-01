package com.fashion.commerce.it;

import com.fashion.commerce.pricing.api.PriceOverrideAdminService;
import com.fashion.commerce.pricing.api.PriceOverrideCommand;
import com.fashion.commerce.pricing.api.RuleScopeType;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.catalog.api.ProductPublishingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A line's promotion policy outlives the pass that resolved it.
 *
 * <p>It used to be a {@code @Transient} field: written during pricing, read
 * moments later by the promotion stage, never stored. That is correct only
 * while the calculation pipeline always prices before it discounts, in one
 * in-memory pass — an ordering nothing enforced and no test pinned.
 *
 * <p>The failure it invited is quiet and expensive: a cart loaded from the
 * database and discounted without being re-priced would read the field's
 * default, ALLOW_PROMOTIONS, and stack a voucher on top of a negotiated price.
 * The contract gets discounted twice and every total still looks plausible.
 */
class CartPromotionPolicyIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired PriceRowRepository prices;
    @Autowired PriceOverrideAdminService overrides;
    @Autowired ProductPublishingService publishing;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID productId;
    UUID variantId;
    UUID organizationId;
    UUID customerId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("PROMO-POLICY");
        productId = fixtures.product("POLICY-SHIRT");
        variantId = fixtures.variant(productId, "POLICY-SHIRT-M");
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(variantId, "INR", new BigDecimal("2999")).store(storeId)));
        tx.executeWithoutResult(s -> publishing.publish("POLICY-SHIRT", "PROMO-POLICY"));

        organizationId = jdbc.queryForObject(
            "INSERT INTO organization (code, name) VALUES ('POLICY-ORG', 'Policy Org') RETURNING id",
            UUID.class);
        customerId = jdbc.queryForObject("""
            INSERT INTO customer (email, organization_id) VALUES (?, ?) RETURNING id
            """, UUID.class, "buyer-" + UUID.randomUUID() + "@example.com", organizationId);
    }

    @Test
    @DisplayName("a negotiated line still says NO_PROMOTIONS after a round trip")
    void negotiated_line_keeps_its_policy_when_reloaded() {
        overrides.create(new PriceOverrideCommand(RuleScopeType.ORGANIZATION, organizationId,
            variantId, "INR", new BigDecimal("1999"), new BigDecimal("2999"),
            null, null, "Negotiated", 0, null, null), "merchant@example.com");

        // The organization is read from the customer, never supplied by the
        // caller — so this is the same path a real B2B session takes.
        UUID cartId = carts.createFor(storeId, "INR", "en-IN", customerId).id();
        carts.addEntry(cartId, variantId, 1);

        assertThat(jdbc.queryForObject(
                "SELECT effective_unit_price FROM cart_entry WHERE cart_id = ?",
                BigDecimal.class, cartId))
            .as("the line was priced by the negotiated override, not the market price")
            .isEqualByComparingTo("1999");

        // The assertion that matters: the policy is on the row, not only in the
        // object that happened to be in memory when pricing ran.
        assertThat(jdbc.queryForObject(
                "SELECT promotion_policy FROM cart_entry WHERE cart_id = ?", String.class, cartId))
            .as("a reload must not silently downgrade this line to ALLOW_PROMOTIONS")
            .isEqualTo("NO_PROMOTIONS");
    }

    @Test
    @DisplayName("an ordinary market-priced line stays open to promotions")
    void ordinary_line_allows_promotions() {
        UUID cartId = carts.create(storeId, "INR", "en-IN").id();
        carts.addEntry(cartId, variantId, 1);

        assertThat(jdbc.queryForObject(
                "SELECT promotion_policy FROM cart_entry WHERE cart_id = ?", String.class, cartId))
            .as("suppression must be the exception, or every voucher silently stops working")
            .isEqualTo("ALLOW_PROMOTIONS");
    }
}
