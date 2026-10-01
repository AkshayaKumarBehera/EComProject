package com.fashion.commerce.payment.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read-only lookup of the merchant accounts a store can transact through. */
@Repository
public class MerchantAccountRepository {

    private final JdbcTemplate jdbc;

    public MerchantAccountRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record MerchantAccount(UUID id, String gateway, String merchantId, boolean active) {}

    /**
     * The store's routing candidates for one payment method, in trial order.
     *
     * <p>A store can list more than one account — for failover, or because
     * different methods settle through different aggregators. A candidate
     * whose {@code method_types} doesn't include {@code methodType} is
     * excluded here rather than left for the caller to filter, so "no
     * candidates" and "no eligible candidates" look the same to the caller.
     */
    public List<MerchantAccount> candidatesForStore(UUID storeId, String methodType) {
        return candidatesForStore(storeId, methodType, null);
    }

    /** The store routes for a method, optionally narrowed to a market-pinned account. */
    public List<MerchantAccount> candidatesForStore(UUID storeId, String methodType,
                                                     UUID merchantAccountId) {
        return jdbc.query("""
            SELECT ma.id, ma.gateway, ma.merchant_id, ma.active
              FROM store_merchant_account sma
              JOIN merchant_account ma ON ma.id = sma.merchant_account_id
             WHERE sma.store_id = ? AND sma.active AND ma.active
               AND (sma.method_types IS NULL OR ? = ANY(sma.method_types))
               AND (CAST(? AS uuid) IS NULL OR ma.id = CAST(? AS uuid))
             ORDER BY sma.priority ASC
            """,
            (rs, n) -> new MerchantAccount(rs.getObject("id", UUID.class), rs.getString("gateway"),
                rs.getString("merchant_id"), rs.getBoolean("active")),
            storeId, methodType, merchantAccountId, merchantAccountId);
    }

    public Optional<MerchantAccount> byId(UUID id) {
        return jdbc.query("SELECT id, gateway, merchant_id, active FROM merchant_account WHERE id = ?",
            (rs, n) -> new MerchantAccount(rs.getObject("id", UUID.class), rs.getString("gateway"),
                rs.getString("merchant_id"), rs.getBoolean("active")),
            id).stream().findFirst();
    }
}
