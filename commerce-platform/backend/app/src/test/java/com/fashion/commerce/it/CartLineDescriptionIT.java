package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductPublishingService;
import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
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
 * A cart line records what it is, rather than only what it points at.
 *
 * <p>What this is <em>not</em> for: outliving a deleted product.
 * {@code cart_entry.variant_id} is {@code ON DELETE CASCADE}, so a deleted
 * variant takes its cart lines with it and the {@code "?"} branch in
 * {@code view()} is unreachable that way. That branch guards a variant row that
 * exists but cannot be summarised, not a missing one.
 *
 * <p>What it is for: the line answers for itself without a join — its SKU, its
 * style, and the currency it was quoted in. That is what support tooling, cart
 * exports and abandoned-cart mail read, none of which should have to resolve a
 * catalogue to say what was in a basket.
 */
class CartLineDescriptionIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired CategoryService categories;
    @Autowired ProductPublishingService publishing;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID productId;
    UUID variantId;
    UUID cartId;

    @BeforeEach
    void world() {
        storeId = fixtures.store("DESC-STORE");
        categories.create("desc-cat");
        productId = fixtures.product("DESC-SHIRT");
        variantId = fixtures.variant(productId, "DESC-SHIRT-M");
        jdbc.update("""
            INSERT INTO product_translation (product_id, locale, name)
            VALUES (?, 'en-IN', 'Classic Linen Shirt')
            """, productId);
        categories.assignProduct("DESC-SHIRT", "desc-cat");
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forVariant(variantId, "INR", new BigDecimal("2999")).store(storeId)));
        tx.executeWithoutResult(s -> publishing.publish("DESC-SHIRT", "DESC-STORE"));

        cartId = carts.create(storeId, "INR", "en-IN").id();
        carts.addEntry(cartId, variantId, 1);
    }

    @Test
    @DisplayName("a priced line records what it is")
    void line_records_its_description() {
        assertThat(jdbc.queryForObject(
            "SELECT sku FROM cart_entry WHERE cart_id = ?", String.class, cartId))
            .isEqualTo("DESC-SHIRT-M");
        assertThat(jdbc.queryForObject(
            "SELECT product_id FROM cart_entry WHERE cart_id = ?", UUID.class, cartId))
            .isEqualTo(productId);
        assertThat(jdbc.queryForObject(
            "SELECT currency FROM cart_entry WHERE cart_id = ?", String.class, cartId))
            .as("the line is quoted in one currency and says so")
            .isEqualTo("INR");
    }

    @Test
    @DisplayName("deleting the variant removes the line, so the row never outlives its product")
    void deleted_variant_cascades_the_line_away() {
        jdbc.update("DELETE FROM product_variant WHERE id = ?", variantId);

        assertThat(carts.get(cartId).lines())
            .as("""
                cart_entry.variant_id is ON DELETE CASCADE. Pinned because the \
                description would otherwise look like protection against this, and \
                a future reader could weaken the FK believing the snapshot covers it.""")
            .isEmpty();
    }

    @Test
    @DisplayName("the line answers for itself without resolving the catalogue")
    void line_is_readable_without_a_join() {
        // What an abandoned-cart mail or a support screen reads: one row, no joins.
        var row = jdbc.queryForMap("""
            SELECT sku, product_name, currency, quantity, line_total
              FROM cart_entry WHERE cart_id = ?
            """, cartId);

        assertThat(row.get("sku")).isEqualTo("DESC-SHIRT-M");
        assertThat(row.get("product_name")).isEqualTo("Classic Linen Shirt");
        assertThat(row.get("currency")).isEqualTo("INR");
    }

    @Test
    @DisplayName("the description tracks a corrected product name")
    void description_is_not_frozen() {
        jdbc.update("""
            UPDATE product_translation SET name = 'Classic Linen Shirt (Relaxed)'
             WHERE product_id = ? AND locale = 'en-IN'
            """, productId);

        // Any mutation recalculates, which is when the line re-describes itself.
        carts.updateQuantity(cartId, variantId, 2);

        assertThat(jdbc.queryForObject(
            "SELECT product_name FROM cart_entry WHERE cart_id = ?", String.class, cartId))
            .as("frozen-at-add would mean a corrected name never reaches the cart")
            .isEqualTo("Classic Linen Shirt (Relaxed)");
    }
}
