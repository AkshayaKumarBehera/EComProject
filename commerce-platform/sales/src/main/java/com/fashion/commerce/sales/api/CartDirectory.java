package com.fashion.commerce.sales.api;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Who owns a cart, and how to find it.
 *
 * <p>Separate from {@link CartService} because these are the questions asked
 * <em>before</em> a caller is allowed to touch a cart, not operations on one.
 * Read-only and JDBC by design, mirroring
 * {@link com.fashion.commerce.shared.store.StoreDirectory}: an authorisation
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
