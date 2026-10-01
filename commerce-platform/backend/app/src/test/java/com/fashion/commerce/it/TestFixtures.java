package com.fashion.commerce.it;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.PessimisticLockingFailureException;

import java.util.UUID;

/**
 * Creates the minimum real parent rows a fixture needs.
 *
 * The shipped schema enforces foreign keys, so a fabricated UUID is not a
 * harmless shortcut — it is simply not a valid reference. A test that inserted
 * one would only pass against a schema we do not deploy, which is worse than
 * no test at all.
 */
final class TestFixtures {

    /** Truncated between tests, ordered so CASCADE has nothing left to surprise us with. */
    private static final String[] SCRATCH_TABLES = {
        "website_market_currency", "website_market_language", "website_market",
        "market_country", "market",
        "payment_transaction_entry", "payment_transaction", "payment_instrument",
        "webhook_event", "merchant_account",
        "wishlist_entry", "wishlist",
        "search_price_projection", "search_document", "search_reindex_queue",
        "review_vote", "product_review",
        "credit_note", "credit_note_series_counter", "return_entry", "return_request",
        "notification_log", "process_event_inbox", "fulfilment_process",
        "consignment_entry", "consignment", "order_entry", "customer_order",
        "promotion_applied_action", "promotion_result", "coupon_redemption",
        "cart_coupon", "coupon_promotion", "customer_coupon", "coupon_generated_batch",
        "coupon", "promotion_compiled_rule", "promotion_store", "promotion_translation",
        "promotion",
        "cart_entry", "cart", "store_warehouse", "delivery_cost", "delivery_mode",
        "oauth_client", "staff_audit", "staff_role", "staff_user",
        "refresh_token", "verification_token", "login_failure", "address", "customer",
        "outbox_event", "invoice_series_counter", "gst_registration", "legal_entity",
        "store_opening_exception", "store_opening_hours",
        "stock_reservation", "stock_level",
        // Before price_row and price_list: a rule or override outliving the
        // fixture it was written against would silently reprice the next test.
        "price_rule_tier", "price_rule", "price_override",
        "price_row", "price_list", "product_price_group",
        "price_rounding_rule", "fx_rate", "b2b_contract", "tax_rate",
        "product_attribute_value", "category_attribute", "attribute_option",
        "attribute_definition", "media_assignment", "media_variant", "media_asset",
        // media_configuration/media_variant_setting are deliberately absent:
        // that row is seeded once by V22 and meant to persist and mutate like
        // real application state, not per-test scratch data — and the
        // MediaConfigurationCache singleton bean has no per-test reset hook,
        // so truncating out from under it would leave the cache holding a
        // stale view of a now-empty table. MediaConfigurationIT resets it
        // through the real update() API instead.
        "product_reference", "product_store", "product_category", "category_parent",
        "category", "product_variant", "product", "price_group", "customer_segment",
        "organization",
        "store", "warehouse", "tax_class"
    };

    private final JdbcTemplate jdbc;

    TestFixtures(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Wipes test-owned tables and restores the reference rows they depend on. */
    void reset() {
        truncateWithDeadlockRetry();
        jdbc.update("INSERT INTO currency (code) VALUES ('INR') ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO locale (code, name) VALUES ('en-IN', 'English (India)') "
                  + "ON CONFLICT DO NOTHING");
    }

    /**
     * A few test contexts run background outbox workers against the shared
     * Testcontainers database. PostgreSQL can detect a transient lock cycle
     * between one of those writes and this all-table TRUNCATE. Retrying the
     * test-only cleanup is safe and keeps that infrastructure race from being
     * reported as a commerce failure.
     */
    private void truncateWithDeadlockRetry() {
        String sql = "TRUNCATE TABLE " + String.join(", ", SCRATCH_TABLES) + " CASCADE";
        for (int attempt = 1; ; attempt++) {
            try {
                jdbc.update(sql);
                return;
            } catch (PessimisticLockingFailureException deadlock) {
                if (attempt == 3) throw deadlock;
                try {
                    Thread.sleep(50L * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw deadlock;
                }
            }
        }
    }

    UUID product(String code) {
        return jdbc.queryForObject(
            "INSERT INTO product (code) VALUES (?) RETURNING id", UUID.class, code);
    }

    UUID variant(UUID productId, String sku) {
        return jdbc.queryForObject(
            "INSERT INTO product_variant (product_id, sku) VALUES (?, ?) RETURNING id",
            UUID.class, productId, sku);
    }

    UUID priceGroup(String code) {
        return jdbc.queryForObject(
            "INSERT INTO price_group (code, name) VALUES (?, ?) RETURNING id",
            UUID.class, code, code);
    }

    UUID segment(String code) {
        return jdbc.queryForObject(
            "INSERT INTO customer_segment (code, name) VALUES (?, ?) RETURNING id",
            UUID.class, code, code);
    }

    UUID store(String code) {
        return jdbc.queryForObject("""
            INSERT INTO store (code, name, default_locale, default_currency)
            VALUES (?, ?, 'en-IN', 'INR') RETURNING id
            """, UUID.class, code, code);
    }

    /** Gives an ordinary commerce test one real prepaid route. */
    UUID paymentRoute(UUID storeId) {
        String suffix = storeId.toString();
        UUID entity = jdbc.queryForObject("""
            INSERT INTO legal_entity(code, legal_name)
            VALUES (?, ?) RETURNING id
            """, UUID.class, "T-" + suffix, "Test entity " + suffix);
        UUID account = jdbc.queryForObject("""
            INSERT INTO merchant_account(legal_entity_id, gateway, merchant_id, active)
            VALUES (?, 'stub', ?, true) RETURNING id
            """, UUID.class, entity, "test-" + suffix);
        jdbc.update("""
            INSERT INTO store_merchant_account(store_id, merchant_account_id, priority, active)
            VALUES (?, ?, 1000, true)
            """, storeId, account);
        return account;
    }

    UUID warehouse(String code) {
        return jdbc.queryForObject(
            "INSERT INTO warehouse (code, name) VALUES (?, ?) RETURNING id",
            UUID.class, code, code);
    }

    UUID taxClass(String code) {
        return jdbc.queryForObject(
            "INSERT INTO tax_class (code, name) VALUES (?, ?) RETURNING id",
            UUID.class, code, code);
    }

    /** Declares an attribute. {@code options} is ignored for non-ENUM types. */
    UUID attribute(String code, String dataType, boolean multiValued, String... options) {
        UUID id = jdbc.queryForObject("""
            INSERT INTO attribute_definition (code, data_type, multi_valued)
            VALUES (?, ?, ?) RETURNING id
            """, UUID.class, code, dataType, multiValued);
        int position = 0;
        for (String option : options) {
            jdbc.update("INSERT INTO attribute_option (attribute_id, code, position) VALUES (?,?,?)",
                id, option, position += 10);
        }
        return id;
    }

    /** Adds one line to a category's attribute template. */
    void categoryAttribute(UUID categoryId, UUID attributeId, boolean mandatory) {
        jdbc.update("""
            INSERT INTO category_attribute (category_id, attribute_id, mandatory)
            VALUES (?, ?, ?)
            """, categoryId, attributeId, mandatory);
    }

    UUID categoryId(String code) {
        return jdbc.queryForObject("SELECT id FROM category WHERE code = ?", UUID.class, code);
    }
}
