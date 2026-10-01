package com.fashion.commerce.it;

import com.fashion.commerce.review.api.*;
import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Reviews.
 *
 * <p>The tables, the moderation status and the verified-purchase flag were all
 * modelled in V1 and never written to, so every listing tile rendered a blank
 * rating. The properties worth pinning are the ones that decide whether a rating
 * can be trusted: who may write one, how many they may write, and what moves the
 * average.
 */
class ReviewsIT extends AbstractIntegrationTest {

    @Autowired ReviewService reviews;
    @Autowired CartService carts;
    @Autowired OrderPlacementService placement;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    UUID storeId, product, variant, warehouse;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        fixtures.paymentRoute(storeId);
        product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-M");

        UUID taxClass = fixtures.taxClass("GST-APPAREL");
        jdbc.update("UPDATE product SET tax_class_id = ? WHERE id = ?", taxClass, product);
        tx.executeWithoutResult(s -> {
            java.time.Instant from = java.time.Instant.now()
                .minus(365, java.time.temporal.ChronoUnit.DAYS);
            taxRates.save(new com.fashion.commerce.tax.domain.TaxRate(
                taxClass, new BigDecimal("0.1200"), BigDecimal.ZERO, from));
            prices.save(com.fashion.commerce.pricing.domain.PriceRow.forVariant(
                variant, "INR", new BigDecimal("1500")));
        });

        UUID entity = jdbc.queryForObject(
            "INSERT INTO legal_entity (code, legal_name, pan) VALUES ('E','E','AAACI1195H') "
          + "RETURNING id", UUID.class);
        UUID registration = jdbc.queryForObject("""
            INSERT INTO gst_registration (legal_entity_id, state_code, state_name, gstin,
                                          invoice_series_prefix)
            VALUES (?, '19', 'West Bengal', '19AAACI1195H1ZS', 'WB') RETURNING id
            """, UUID.class, entity);
        warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state_code, gst_registration_id,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('KOL-DC','KOL-DC','DISTRIBUTION_CENTER','19', ?, true, true, true) RETURNING id
            """, UUID.class, registration);
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id, priority) VALUES (?,?,?)",
            storeId, warehouse, 100);
        jdbc.update("INSERT INTO stock_level (variant_id, warehouse_id, quantity_on_hand) "
                  + "VALUES (?, ?, 500)", variant, warehouse);
    }

    @Autowired com.fashion.commerce.tax.persistence.TaxRateRepository taxRates;
    @Autowired com.fashion.commerce.pricing.persistence.PriceRowRepository prices;

    // ------------------------------------------------------------ scaffolding

    private UUID customer(String phone) {
        return jdbc.queryForObject("""
            INSERT INTO customer (email, phone, first_name, status, phone_verified)
            VALUES (?, ?, 'Test', 'ACTIVE', true) RETURNING id
            """, UUID.class, phone + "@example.com", phone);
    }

    /** A customer who bought and received the product — the only kind that may review. */
    private UUID buyerWhoReceived(String phone) {
        UUID customerId = customer(phone);
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        OrderView order = tx.execute(s -> placement.place(new PlaceOrderCommand(cart.id(),
            "Test Buyer", phone, "1 Road", null, "Kolkata", "19", "700016",
            null, customerId)));
        jdbc.update("UPDATE consignment SET delivered_at = now(), status = 'DELIVERED' "
                  + "WHERE order_id = ?", order.id());
        return customerId;
    }

    private ReviewView writeReview(UUID customerId, int rating, String fit) {
        return reviews.write(new ReviewCommand("KURTA-001", null, rating,
            "Lovely", "Soft cotton, washes well", fit), customerId);
    }

    private BigDecimal storedAverage() {
        return jdbc.queryForObject(
            "SELECT average_rating FROM product WHERE id = ?", BigDecimal.class, product);
    }

    private int storedCount() {
        return jdbc.queryForObject(
            "SELECT review_count FROM product WHERE id = ?", Integer.class, product);
    }

    // ------------------------------------------------------------- who may write

    @Test
    @DisplayName("a customer who never bought it cannot review it")
    void purchase_is_required() {
        UUID stranger = customer("9800000001");

        // Removes the whole category of review spam rather than employing
        // someone to moderate it.
        assertThatThrownBy(() -> tx.execute(s -> writeReview(stranger, 5, null)))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("once your order has been delivered");
    }

    @Test
    @DisplayName("an order still in transit does not entitle a review")
    void delivery_is_required() {
        UUID customerId = customer("9800000002");
        CartView cart = carts.create(storeId, "INR", "en-IN");
        carts.addEntry(cart.id(), variant, 1);
        tx.execute(s -> placement.place(new PlaceOrderCommand(cart.id(), "Test", "9800000002",
            "1 Road", null, "Kolkata", "19", "700016", null, customerId)));

        // An opinion of a garment nobody has held is not a review, and an order
        // in transit is exactly what a fraudulent reviewer would use.
        assertThatThrownBy(() -> tx.execute(s -> writeReview(customerId, 5, null)))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("a buyer who received it can review it, and it is marked verified")
    void buyer_can_review() {
        UUID buyer = buyerWhoReceived("9800000003");

        ReviewView review = tx.execute(s -> writeReview(buyer, 5, "TRUE_TO_SIZE"));

        assertThat(review.rating()).isEqualTo(5);
        assertThat(review.verifiedPurchase()).isTrue();
        assertThat(review.status())
            .as("published text carrying the brand's name waits for a human")
            .isEqualTo("PENDING");
    }

    @Test
    @DisplayName("one review per customer per product")
    void one_review_each() {
        UUID buyer = buyerWhoReceived("9800000004");
        tx.execute(s -> writeReview(buyer, 5, null));

        // Five reviews from one unhappy afternoon would move the average as
        // though five people disliked it.
        assertThatThrownBy(() -> tx.execute(s -> writeReview(buyer, 1, null)))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already reviewed");
    }

    @Test
    @DisplayName("a rating outside one to five is refused")
    void rating_is_bounded() {
        UUID buyer = buyerWhoReceived("9800000005");

        assertThatThrownBy(() -> tx.execute(s -> writeReview(buyer, 6, null)))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("an unrecognised fit verdict is refused")
    void fit_feedback_is_constrained() {
        UUID buyer = buyerWhoReceived("9800000006");

        assertThatThrownBy(() -> tx.execute(s -> writeReview(buyer, 5, "ENORMOUS")))
            .isInstanceOf(BusinessException.class);
    }

    // ----------------------------------------------------- what moves the average

    @Test
    @DisplayName("a pending review does not count towards the rating")
    void pending_does_not_count() {
        UUID buyer = buyerWhoReceived("9800000007");
        tx.execute(s -> writeReview(buyer, 5, null));

        // Otherwise a review that is later rejected has already moved the number
        // every shopper saw.
        assertThat(storedAverage()).isNull();
        assertThat(storedCount()).isZero();
        assertThat(reviews.summaryFor("KURTA-001").reviewCount()).isZero();
    }

    @Test
    @DisplayName("approving a review updates the product's rating")
    void approval_updates_the_aggregate() {
        UUID buyer = buyerWhoReceived("9800000008");
        ReviewView review = tx.execute(s -> writeReview(buyer, 4, null));

        tx.executeWithoutResult(s -> reviews.approve(review.id(), "mod@example.com"));

        assertThat(storedAverage()).isEqualByComparingTo("4.0");
        assertThat(storedCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("rejecting an approved review takes its stars back out")
    void rejection_recalculates() {
        UUID first = buyerWhoReceived("9800000009");
        UUID second = buyerWhoReceived("9800000010");
        ReviewView five = tx.execute(s -> writeReview(first, 5, null));
        ReviewView one = tx.execute(s -> writeReview(second, 1, null));
        tx.executeWithoutResult(s -> reviews.approve(five.id(), "mod@example.com"));
        tx.executeWithoutResult(s -> reviews.approve(one.id(), "mod@example.com"));
        assertThat(storedAverage()).isEqualByComparingTo("3.0");

        tx.executeWithoutResult(s -> reviews.reject(one.id(), "mod@example.com", "Abusive"));

        // Recomputed rather than decremented: an incremental counter is exactly
        // what silently keeps a taken-down review in the average.
        assertThat(storedAverage()).isEqualByComparingTo("5.0");
        assertThat(storedCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("re-applying the same outcome is refused")
    void repeating_an_outcome_is_refused() {
        UUID buyer = buyerWhoReceived("9800000011");
        ReviewView review = tx.execute(s -> writeReview(buyer, 5, null));
        tx.executeWithoutResult(s -> reviews.approve(review.id(), "mod@example.com"));

        // It decides nothing, and it would overwrite the record of who decided
        // and when.
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            reviews.approve(review.id(), "someone.else@example.com")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already approved");
    }

    @Test
    @DisplayName("a reinstated review counts again")
    void reinstatement_is_possible() {
        UUID buyer = buyerWhoReceived("9800000012");
        ReviewView review = tx.execute(s -> writeReview(buyer, 4, null));
        tx.executeWithoutResult(s -> reviews.approve(review.id(), "mod@example.com"));
        tx.executeWithoutResult(s -> reviews.reject(review.id(), "mod@example.com", "Mistake"));
        assertThat(storedCount()).isZero();

        // Moderators get things wrong, and a takedown that cannot be undone
        // turns every borderline call into an argument.
        tx.executeWithoutResult(s -> reviews.approve(review.id(), "lead@example.com"));

        assertThat(storedAverage()).isEqualByComparingTo("4.0");
        assertThat(storedCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("only approved reviews are published")
    void only_approved_are_shown() {
        UUID shown = buyerWhoReceived("9800000014");
        UUID hidden = buyerWhoReceived("9800000015");
        ReviewView approved = tx.execute(s -> writeReview(shown, 5, null));
        tx.execute(s -> writeReview(hidden, 1, null));
        tx.executeWithoutResult(s -> reviews.approve(approved.id(), "mod@example.com"));

        assertThat(reviews.publishedFor("KURTA-001")).singleElement()
            .satisfies(r -> assertThat(r.rating()).isEqualTo(5));
    }

    // ---------------------------------------------------------------- summary

    @Test
    @DisplayName("the summary carries the distribution, not just the mean")
    void summary_carries_the_distribution() {
        for (int i = 0; i < 3; i++) {
            UUID buyer = buyerWhoReceived("98000001" + (20 + i));
            int stars = i == 0 ? 1 : 5;
            ReviewView review = tx.execute(s -> writeReview(buyer, stars, null));
            tx.executeWithoutResult(s -> reviews.approve(review.id(), "mod@example.com"));
        }

        RatingSummary summary = reviews.summaryFor("KURTA-001");

        // Two fives and a one average to 3.7, which describes nobody's opinion.
        // The split is the part a shopper can actually use.
        assertThat(summary.average()).isEqualByComparingTo("3.7");
        assertThat(summary.reviewCount()).isEqualTo(3);
        assertThat(summary.distribution()).containsEntry(5, 2).containsEntry(1, 1);
    }

    @Test
    @DisplayName("the fit verdict is the most common answer, not an average of them")
    void fit_verdict_is_modal() {
        String[] verdicts = {"RUNS_SMALL", "RUNS_SMALL", "RUNS_LARGE"};
        for (int i = 0; i < verdicts.length; i++) {
            UUID buyer = buyerWhoReceived("98000002" + (30 + i));
            String fit = verdicts[i];
            ReviewView review = tx.execute(s -> writeReview(buyer, 4, fit));
            tx.executeWithoutResult(s -> reviews.approve(review.id(), "mod@example.com"));
        }

        RatingSummary summary = reviews.summaryFor("KURTA-001");

        // Averaging "runs small" and "runs large" into "true to size" would be
        // worse than saying nothing at all.
        assertThat(summary.fitVerdict()).isEqualTo("RUNS_SMALL");
        assertThat(summary.fitResponses()).isEqualTo(3);
    }

    @Test
    @DisplayName("an unreviewed product reports empty rather than zero stars")
    void unreviewed_is_empty() {
        RatingSummary summary = reviews.summaryFor("KURTA-001");

        // A zero-star average would sort an unreviewed product below a badly
        // reviewed one, which is not what "no reviews yet" means.
        assertThat(summary.average()).isNull();
        assertThat(summary.reviewCount()).isZero();
    }

    // ------------------------------------------------------------------ votes

    @Test
    @DisplayName("a customer cannot vote on their own review")
    void no_self_voting() {
        UUID buyer = buyerWhoReceived("9800000040");
        ReviewView review = tx.execute(s -> writeReview(buyer, 5, null));
        tx.executeWithoutResult(s -> reviews.approve(review.id(), "mod@example.com"));

        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            reviews.markHelpful(review.id(), buyer, true)))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("a customer votes on a review once")
    void one_vote_each() {
        UUID author = buyerWhoReceived("9800000041");
        UUID voter = customer("9800000042");
        ReviewView review = tx.execute(s -> writeReview(author, 5, null));
        tx.executeWithoutResult(s -> reviews.approve(review.id(), "mod@example.com"));

        tx.executeWithoutResult(s -> reviews.markHelpful(review.id(), voter, true));

        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            reviews.markHelpful(review.id(), voter, true)))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("already voted");
        assertThat(reviews.publishedFor("KURTA-001").getFirst().helpfulCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("an unpublished review cannot be voted on")
    void cannot_vote_on_pending() {
        UUID author = buyerWhoReceived("9800000043");
        UUID voter = customer("9800000044");
        ReviewView review = tx.execute(s -> writeReview(author, 5, null));

        // It is not visible, so a vote on it could only have come from someone
        // who went looking for the id.
        assertThatThrownBy(() -> tx.executeWithoutResult(s ->
            reviews.markHelpful(review.id(), voter, true)))
            .isInstanceOf(BusinessException.class);
    }
}
