package com.fashion.commerce.it;

import com.fashion.commerce.sales.api.CartService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A cart can be referred to by a person, and knows whose account it is for.
 */
class CartIdentityIT extends AbstractIntegrationTest {

    @Autowired CartService carts;
    @Autowired JdbcTemplate jdbc;

    UUID storeId;
    UUID organizationId;
    UUID b2bCustomer;
    UUID consumer;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IDENT-STORE");
        // Unique per test: fixtures.reset() does not clear organization or
        // customer, so a fixed code collides on the second test in the class.
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        organizationId = jdbc.queryForObject("""
            INSERT INTO organization (code, name) VALUES (?, 'Acme Retail') RETURNING id
            """, UUID.class, "ACME-" + suffix);
        b2bCustomer = customer("buyer-" + suffix + "@acme.example", organizationId);
        consumer = customer("shopper-" + suffix + "@example.com", null);
    }

    private UUID customer(String email, UUID organization) {
        return jdbc.queryForObject("""
            INSERT INTO customer (email, organization_id) VALUES (?, ?) RETURNING id
            """, UUID.class, email, organization);
    }

    @Test
    @DisplayName("every cart gets a reference a person can read out")
    void cart_has_a_quotable_number() {
        UUID cartId = carts.create(storeId, "INR", "en-IN").id();

        String number = jdbc.queryForObject(
            "SELECT cart_number FROM cart WHERE id = ?", String.class, cartId);

        assertThat(number)
            .as("a UUID is unreadable aloud and unrecognisable on sight")
            .startsWith("CRT-");
    }

    @Test
    @DisplayName("cart numbers are unique, so one reference means one basket")
    void cart_numbers_do_not_collide() {
        String first = numberOf(carts.create(storeId, "INR", "en-IN").id());
        String second = numberOf(carts.create(storeId, "INR", "en-IN").id());

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @DisplayName("a B2B cart carries its account from the moment it is created")
    void b2b_cart_knows_its_organization() {
        UUID cartId = carts.createFor(storeId, "INR", "en-IN", b2bCustomer).id();

        assertThat(jdbc.queryForObject(
            "SELECT organization_id FROM cart WHERE id = ?", UUID.class, cartId))
            .as("an approval rule or a contract price needs this before the order exists")
            .isEqualTo(organizationId);
    }

    @Test
    @DisplayName("a consumer cart has no organization rather than a placeholder one")
    void consumer_cart_has_no_organization() {
        UUID cartId = carts.createFor(storeId, "INR", "en-IN", consumer).id();

        assertThat(jdbc.queryForObject(
            "SELECT organization_id FROM cart WHERE id = ?", UUID.class, cartId)).isNull();
    }

    @Test
    @DisplayName("a guest cart has no organization, because nobody has claimed it")
    void guest_cart_has_no_organization() {
        UUID cartId = carts.createGuest(storeId, "INR", "en-IN").id();

        assertThat(jdbc.queryForObject(
            "SELECT organization_id FROM cart WHERE id = ?", UUID.class, cartId)).isNull();
        assertThat(numberOf(cartId)).startsWith("CRT-");
    }

    private String numberOf(UUID cartId) {
        return jdbc.queryForObject("SELECT cart_number FROM cart WHERE id = ?", String.class, cartId);
    }
}
