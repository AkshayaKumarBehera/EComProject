package com.fashion.commerce.it;

import com.fashion.commerce.pricing.domain.PriceRow;
import com.fashion.commerce.pricing.persistence.PriceRowRepository;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import com.fashion.commerce.wishlist.api.WishlistService;
import com.fashion.commerce.wishlist.api.WishlistView;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * The wishlist.
 *
 * <p>The properties worth testing are the ones that make it a shopping tool
 * rather than a bookmark list: prices are current rather than remembered, a
 * style can be saved before a size is chosen, and one customer's list is
 * invisible to another.
 */
class WishlistIT extends AbstractIntegrationTest {

    @Autowired WishlistService wishlists;
    @Autowired CartService carts;
    @Autowired PriceRowRepository prices;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, ananya, rahul, product, variantM;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        ananya = customer("9800000001", "ananya@example.com");
        rahul  = customer("9800000002", "rahul@example.com");

        product  = fixtures.product("KURTA-001");
        variantM = fixtures.variant(product, "KURTA-001-M");
        jdbc.update("INSERT INTO product_translation (product_id, locale, name)"
            + " VALUES (?, 'en-IN', 'Chikankari cotton kurta')", product);
        tx.executeWithoutResult(s -> prices.save(
            PriceRow.forProduct(product, "INR", new BigDecimal("1299")).mrp(new BigDecimal("2199"))));
    }

    private UUID customer(String phone, String email) {
        return jdbc.queryForObject("""
            INSERT INTO customer (email, phone, customer_type) VALUES (?, ?, 'REGISTERED')
            RETURNING id
            """, UUID.class, email, phone);
    }

    @Test
    @DisplayName("the list is created on first use, not before")
    void created_on_demand() {
        WishlistView view = wishlists.getDefault(ananya);

        assertThat(view.id()).isNotNull();
        assertThat(view.items()).isEmpty();
        assertThat(view.name()).isEqualTo("My Wishlist");
    }

    @Test
    @DisplayName("a style can be saved before a size is chosen")
    void saves_without_a_variant() {
        WishlistView view = wishlists.add(ananya, null, "KURTA-001", null);

        assertThat(view.items()).singleElement().satisfies(item -> {
            assertThat(item.productCode()).isEqualTo("KURTA-001");
            assertThat(item.variantId()).isNull();
            assertThat(item.productName())
                .as("the saved item shows its name, not its code")
                .isEqualTo("Chikankari cotton kurta");
        });
    }

    @Test
    @DisplayName("saved items carry the current price and saving, not the price when saved")
    void price_is_resolved_on_read() {
        wishlists.add(ananya, null, "KURTA-001", variantM);

        assertThat(wishlists.getDefault(ananya).items()).singleElement().satisfies(item -> {
            assertThat(item.price()).isEqualByComparingTo("1299");
            assertThat(item.mrp()).isEqualByComparingTo("2199");
            assertThat(item.discountPercent()).isEqualTo(41);
        });

        // The reason to revisit a wishlist is to see whether something moved.
        tx.executeWithoutResult(s -> {
            jdbc.update("DELETE FROM price_row WHERE product_id = ?", product);
            prices.save(PriceRow.forProduct(product, "INR", new BigDecimal("899"))
                .mrp(new BigDecimal("2199")));
        });

        assertThat(wishlists.getDefault(ananya).items().getFirst().price())
            .isEqualByComparingTo("899");
    }

    @Test
    @DisplayName("saving the same thing twice does not duplicate it")
    void add_is_idempotent() {
        wishlists.add(ananya, null, "KURTA-001", variantM);
        WishlistView view = wishlists.add(ananya, null, "KURTA-001", variantM);

        assertThat(view.items()).hasSize(1);
    }

    @Test
    @DisplayName("the same style in two sizes is two entries")
    void variants_are_separate_entries() {
        UUID variantL = fixtures.variant(product, "KURTA-001-L");
        wishlists.add(ananya, null, "KURTA-001", variantM);
        WishlistView view = wishlists.add(ananya, null, "KURTA-001", variantL);

        assertThat(view.items()).hasSize(2);
    }

    @Test
    @DisplayName("a size from a different product is refused")
    void variant_must_belong_to_the_product() {
        UUID other = fixtures.product("SAREE-001");
        UUID otherVariant = fixtures.variant(other, "SAREE-001-FREE");

        assertThatThrownBy(() -> wishlists.add(ananya, null, "KURTA-001", otherVariant))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("does not belong to");
    }

    @Test
    @DisplayName("one customer cannot see another's saved products")
    void lists_are_isolated() {
        wishlists.add(ananya, null, "KURTA-001", variantM);

        assertThat(wishlists.getDefault(rahul).items())
            .as("a wishlist is personal data; the lookup is scoped by owner")
            .isEmpty();
        assertThat(wishlists.getDefault(ananya).items()).hasSize(1);
    }

    @Test
    @DisplayName("removing another customer's entry is refused, not silently ignored")
    void cannot_remove_across_customers() {
        UUID entryId = wishlists.add(ananya, null, "KURTA-001", variantM).items().getFirst().entryId();

        // Not found rather than forbidden — the lookup is scoped by owner in the
        // predicate, the same as every other cross-customer boundary here, so
        // Rahul's request can't even confirm the entry exists.
        assertThatThrownBy(() -> wishlists.remove(rahul, entryId))
            .isInstanceOf(BusinessException.class);

        assertThat(wishlists.getDefault(ananya).items())
            .as("the entry belongs to Ananya and must survive Rahul's request")
            .hasSize(1);
    }

    @Test
    @DisplayName("moving to the cart adds the item and clears it from the list")
    void move_to_cart() {
        UUID entryId = wishlists.add(ananya, null, "KURTA-001", variantM).items().getFirst().entryId();
        CartView cart = carts.create(storeId, "INR", "en-IN");

        WishlistView after = wishlists.moveToCart(ananya, entryId, cart.id());

        assertThat(after.items()).isEmpty();
        assertThat(carts.get(cart.id()).lines()).singleElement()
            .satisfies(line -> assertThat(line.variantId()).isEqualTo(variantM));
    }

    @Test
    @DisplayName("moving to the cart without a size asks for one rather than guessing")
    void move_to_cart_requires_a_size() {
        UUID entryId = wishlists.add(ananya, null, "KURTA-001", null).items().getFirst().entryId();
        CartView cart = carts.create(storeId, "INR", "en-IN");

        // Guessing a size is the fastest route to a return.
        assertThatThrownBy(() -> wishlists.moveToCart(ananya, entryId, cart.id()))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Choose a size");
    }

    @Test
    @DisplayName("a withdrawn product drops out of the list rather than showing a dead tile")
    void withdrawn_products_disappear() {
        wishlists.add(ananya, null, "KURTA-001", variantM);
        jdbc.update("DELETE FROM product WHERE id = ?", product);

        assertThat(wishlists.getDefault(ananya).items()).isEmpty();
    }

    // ------------------------------------------------------------ named lists

    @Test
    @DisplayName("a new customer already has one card — the default list, not an empty page")
    void starts_with_one_card() {
        assertThat(wishlists.listsFor(ananya)).singleElement().satisfies(card -> {
            assertThat(card.name()).isEqualTo("My Wishlist");
            assertThat(card.defaultList()).isTrue();
            assertThat(card.itemCount()).isZero();
        });
    }

    @Test
    @DisplayName("a named list is its own card, never the default")
    void creates_a_named_list() {
        var created = wishlists.createList(ananya, "Diwali shopping");

        assertThat(created.name()).isEqualTo("Diwali shopping");
        assertThat(created.defaultList()).isFalse();
        assertThat(wishlists.listsFor(ananya)).hasSize(2);
    }

    @Test
    @DisplayName("a blank name is refused")
    void blank_name_is_refused() {
        assertThatThrownBy(() -> wishlists.createList(ananya, "   "))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("renaming updates the card, not the list's contents")
    void renames_a_list() {
        var created = wishlists.createList(ananya, "Diwali shopping");
        wishlists.add(ananya, created.id(), "KURTA-001", variantM);

        var renamed = wishlists.renameList(ananya, created.id(), "Festive edit");

        assertThat(renamed.name()).isEqualTo("Festive edit");
        assertThat(wishlists.get(ananya, created.id()).items()).hasSize(1);
    }

    @Test
    @DisplayName("a customer must always have somewhere for a saved item to land")
    void refuses_to_delete_the_last_list() {
        var only = wishlists.listsFor(ananya).getFirst();

        assertThatThrownBy(() -> wishlists.deleteList(ananya, only.id()))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("at least one");
    }

    @Test
    @DisplayName("deleting the default list promotes the next-oldest one")
    void deleting_the_default_promotes_another() {
        var original = wishlists.listsFor(ananya).getFirst();
        var second = wishlists.createList(ananya, "Diwali shopping");

        wishlists.deleteList(ananya, original.id());

        assertThat(wishlists.listsFor(ananya)).singleElement().satisfies(card -> {
            assertThat(card.id()).isEqualTo(second.id());
            assertThat(card.defaultList()).isTrue();
        });
    }

    @Test
    @DisplayName("deleting a list removes its saved items too")
    void deleting_a_list_removes_its_items() {
        wishlists.getDefault(ananya); // so "Diwali shopping" is not the only list
        var second = wishlists.createList(ananya, "Diwali shopping");
        wishlists.add(ananya, second.id(), "KURTA-001", variantM);

        wishlists.deleteList(ananya, second.id());

        assertThatThrownBy(() -> wishlists.get(ananya, second.id()))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("an item saved to the default list can be organized into a named one")
    void moves_an_item_between_lists() {
        UUID entryId = wishlists.add(ananya, null, "KURTA-001", variantM).items().getFirst().entryId();
        var target = wishlists.createList(ananya, "Diwali shopping");

        wishlists.moveEntry(ananya, entryId, target.id());

        assertThat(wishlists.getDefault(ananya).items()).isEmpty();
        assertThat(wishlists.get(ananya, target.id()).items()).hasSize(1);
    }
}
