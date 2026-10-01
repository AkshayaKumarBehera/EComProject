package com.fashion.commerce.sales.api;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Who owns a cart, and how to find it.
 *
 * <p>Separate from {@link CartService} because these are the questions asked
 * <em>before</em> a caller is allowed to touch a cart, not operations on one.
 * Read-only and JDBC by design, mirroring
 * {@link com.fashion.commerce.store.api.StoreDirectory}: an authorisation
 * check that can mutate what it is checking is not a check.
 */
@Component
public class CartDirectory {

    /**
     * A cart's identity, without its contents.
     *
     * <p>{@code customerId} and {@code guestToken} are the two mutually
     * exclusive forms of ownership. Both null means the cart predates ownership
     * being recorded and belongs to nobody — see {@link #isClaimable}.
     */
    public record CartRef(UUID id, UUID storeId, UUID customerId,
                          String guestToken, String status, UUID deliveryAddressId) {

        public boolean isAnonymous() {
            return customerId == null;
        }

        /**
         * Whether this cart has no owner at all.
         *
         * <p>Carts created before ownership existed have neither a customer nor
         * a token. Nothing may reach one through an authorised path, because
         * there is no claim that could be verified — the alternative is handing
         * it to whoever asks first.
         */
        public boolean isClaimable() {
            return customerId == null && (guestToken == null || guestToken.isBlank());
        }
    }

    private static final String SELECT = """
        SELECT id, store_id, customer_id, guest_token, status, delivery_address_id
          FROM cart
        """;

    private final JdbcTemplate jdbc;

    public CartDirectory(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<CartRef> byId(UUID cartId) {
        return jdbc.query(SELECT + " WHERE id = ?", CartDirectory::map, cartId)
            .stream().findFirst();
    }

    /** The guest token is the credential, so this lookup is the authorisation. */
    public Optional<CartRef> byGuestToken(String guestToken) {
        if (guestToken == null || guestToken.isBlank()) return Optional.empty();
        return jdbc.query(SELECT + " WHERE guest_token = ?", CartDirectory::map, guestToken)
            .stream().findFirst();
    }

    /**
     * What OCC's {@code cartId=current} means for a signed-in customer: the cart
     * they last touched, which is the one their session is showing.
     */
    public Optional<CartRef> latestActiveFor(UUID customerId) {
        return jdbc.query(SELECT + """
             WHERE customer_id = ? AND status = 'ACTIVE'
             ORDER BY updated_at DESC
             LIMIT 1
            """, CartDirectory::map, customerId).stream().findFirst();
    }

    /** One stale cart, for the admin's own "why didn't they check out" view — see {@link #abandoned}. */
    public record AbandonedCartRow(UUID id, UUID storeId, UUID customerId, String guestEmail,
                                   BigDecimal grandTotal, String currency, int itemCount,
                                   Instant updatedAt) {}

    public record AbandonedCartPage(List<AbandonedCartRow> items, long totalCount, int page, int size) {}

    /**
     * Carts still {@code ACTIVE} but untouched since {@code olderThan} ago —
     * read-only, per the architecture report's own scope note: this is
     * visibility, not cart management. Deliberately not {@code status =
     * 'ABANDONED'}: that value is set only when a customer explicitly clears
     * their own cart ({@code CartService.discard}), which is the opposite of
     * what a recovery list wants — a cart someone simply walked away from is
     * still {@code ACTIVE}, just old.
     *
     * <p>{@code olderThan} is a threshold rather than a fixed window: what
     * counts as abandoned differs by store and season, and an hour during a
     * flash sale is a very different signal than an hour on an ordinary day.
     */
    public AbandonedCartPage abandoned(Duration olderThan, int page, int size) {
        java.sql.Timestamp cutoff = java.sql.Timestamp.from(Instant.now().minus(olderThan));
        int limit = Math.min(size, 100);
        int offset = page * limit;

        Long total = jdbc.queryForObject(
            "SELECT count(*) FROM cart WHERE status = 'ACTIVE' AND updated_at < ?",
            Long.class, cutoff);

        List<AbandonedCartRow> items = jdbc.query("""
            SELECT c.id, c.store_id, c.customer_id, c.guest_email,
                   COALESCE(c.grand_total, 0) AS grand_total, c.currency, c.updated_at,
                   COALESCE(SUM(ce.quantity), 0) AS item_count
              FROM cart c
              LEFT JOIN cart_entry ce ON ce.cart_id = c.id
             WHERE c.status = 'ACTIVE' AND c.updated_at < ?
             GROUP BY c.id
             ORDER BY c.updated_at ASC
             LIMIT ? OFFSET ?
            """,
            (rs, n) -> new AbandonedCartRow(
                rs.getObject("id", UUID.class), rs.getObject("store_id", UUID.class),
                rs.getObject("customer_id", UUID.class), rs.getString("guest_email"),
                rs.getBigDecimal("grand_total"), rs.getString("currency"),
                rs.getInt("item_count"),
                rs.getTimestamp("updated_at").toInstant()),
            cutoff, limit, offset);

        return new AbandonedCartPage(items, total == null ? 0 : total, page, size);
    }

    private static CartRef map(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        return new CartRef(
            rs.getObject("id", UUID.class),
            rs.getObject("store_id", UUID.class),
            rs.getObject("customer_id", UUID.class),
            rs.getString("guest_token"),
            rs.getString("status"),
            rs.getObject("delivery_address_id", UUID.class));
    }
}
