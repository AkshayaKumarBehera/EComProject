package com.fashion.commerce.it;

import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.store.api.CommerceContextResolver;
import com.fashion.commerce.store.api.CommerceContextResolver.RequestSignals;
import com.fashion.commerce.store.api.WebsiteAdminService;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The Website names the channel, and it travels to the context, the cart and
 * the order.
 *
 * <p>{@code store_channel} existed since Store Management Phase 3 and nothing
 * ever resolved one, so {@code CommerceContext.channelId} was null from the day
 * it was added. The missing piece was never the context field — it was that no
 * entity said which channel a request belonged to.
 */
class WebsiteChannelIT extends AbstractIntegrationTest {

    @Autowired CommerceContextResolver contexts;
    @Autowired WebsiteAdminService websites;
    @Autowired CartService carts;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID websiteId;
    UUID webChannel;

    @BeforeEach
    void world() {
        storeId = fixtures.store("CHAN-STORE");
        websiteId = jdbc.queryForObject("""
            INSERT INTO website (store_id, code, name, domain, base_url, country, status)
            VALUES (?, 'CHAN-WEB', 'Chan Web', 'chan.example.com',
                    'https://chan.example.com', 'IN', 'ACTIVE') RETURNING id
            """, UUID.class, storeId);
        webChannel = channel(storeId, "WEB", "Web");

        UUID marketId = jdbc.queryForObject("""
            INSERT INTO market (code, name, status, country, tax_regime, url_prefix)
            VALUES ('CHAN-IN', 'India', 'ACTIVE', 'IN', 'NONE', 'chan-in') RETURNING id
            """, UUID.class);
        jdbc.update("INSERT INTO market_country (market_id, country_code, is_default) VALUES (?,'IN',true)",
            marketId);
        UUID wm = jdbc.queryForObject("""
            INSERT INTO website_market (website_id, market_id, status, is_default, default_currency)
            VALUES (?, ?, 'ACTIVE', true, 'INR') RETURNING id
            """, UUID.class, websiteId, marketId);
        jdbc.update("""
            INSERT INTO website_market_currency (website_market_id, currency, enabled, is_default)
            VALUES (?, 'INR', true, true)
            """, wm);
        jdbc.update("""
            INSERT INTO website_market_language (website_market_id, locale, enabled, is_default)
            VALUES (?, 'en-IN', true, true)
            """, wm);
    }

    private UUID channel(UUID owningStore, String code, String name) {
        return jdbc.queryForObject("""
            INSERT INTO store_channel (store_id, code, name, channel_type, status)
            VALUES (?, ?, ?, 'WEB', 'ACTIVE') RETURNING id
            """, UUID.class, owningStore, code, name);
    }

    @Test
    @DisplayName("a request resolves the channel its website serves")
    void channel_reaches_the_context() {
        tx.executeWithoutResult(s -> websites.assignChannel(websiteId, webChannel));

        CommerceContext context = contexts.resolve(RequestSignals.ofHost("chan.example.com"))
            .orElseThrow();

        assertThat(context.channelId())
            .as("null since Phase 3, because nothing said which channel a request belonged to")
            .isEqualTo(webChannel);
    }

    @Test
    @DisplayName("a website with no channel resolves a null one rather than guessing")
    void unassigned_channel_stays_null() {
        CommerceContext context = contexts.resolve(RequestSignals.ofHost("chan.example.com"))
            .orElseThrow();

        assertThat(context.channelId())
            .as("a store with no channels configured has none to point at")
            .isNull();
    }

    @Test
    @DisplayName("a website cannot serve a channel belonging to another store")
    void foreign_channel_is_refused() {
        UUID otherStore = fixtures.store("CHAN-OTHER");
        UUID foreign = channel(otherStore, "WEB-2", "Other Web");

        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
                websites.assignChannel(websiteId, foreign)))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("different store");
    }

    @Test
    @DisplayName("clearing the channel is allowed and leaves nothing behind")
    void channel_can_be_cleared() {
        tx.executeWithoutResult(s -> websites.assignChannel(websiteId, webChannel));
        tx.executeWithoutResult(s -> websites.assignChannel(websiteId, null));

        assertThat(jdbc.queryForObject(
            "SELECT channel_id FROM website WHERE id = ?", UUID.class, websiteId)).isNull();
    }

    @Test
    @DisplayName("a cart records how it was being shopped")
    void cart_carries_the_channel() {
        tx.executeWithoutResult(s -> websites.assignChannel(websiteId, webChannel));
        CommerceContext context = contexts.resolve(RequestSignals.ofHost("chan.example.com"))
            .orElseThrow();

        UUID cartId = carts.create(storeId, "INR", "en-IN",
            com.fashion.commerce.sales.api.CartContext.from(context)).id();

        assertThat(jdbc.queryForObject(
            "SELECT channel_id FROM cart WHERE id = ?", UUID.class, cartId))
            .isEqualTo(webChannel);
    }
}
