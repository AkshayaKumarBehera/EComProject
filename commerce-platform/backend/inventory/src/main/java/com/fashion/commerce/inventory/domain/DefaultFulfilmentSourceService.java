package com.fashion.commerce.inventory.domain;

import com.fashion.commerce.inventory.api.FulfilmentSource;
import com.fashion.commerce.inventory.api.FulfilmentSource.PartnerRef;
import com.fashion.commerce.inventory.api.FulfilmentSourceService;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * JDBC rather than JPA: this is a read across two tables that the dispatch
 * path needs as one flat answer, and mapping {@code fulfilment_partner} as an
 * entity would invite someone to write through it from the fulfilment path —
 * exactly what {@link FulfilmentSourceService}'s own javadoc rules out.
 */
@Service
class DefaultFulfilmentSourceService implements FulfilmentSourceService {

    private final JdbcTemplate jdbc;

    DefaultFulfilmentSourceService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    @Transactional(readOnly = true)
    public FulfilmentSource forWarehouse(UUID warehouseId) {
        FulfilmentSource source = jdbc.query("""
            SELECT w.id, w.code, w.name, w.fulfilment_mode,
                   p.id AS partner_id, p.code AS partner_code, p.name AS partner_name,
                   p.mode AS partner_mode, p.endpoint_url, p.credentials_ref,
                   p.lead_time_days, p.active AS partner_active
              FROM warehouse w
              LEFT JOIN fulfilment_partner p ON p.id = w.fulfilment_partner_id
             WHERE w.id = ?
            """,
            (rs, n) -> {
                UUID partnerId = rs.getObject("partner_id", UUID.class);
                PartnerRef partner = partnerId == null ? null : new PartnerRef(
                    partnerId, rs.getString("partner_code"), rs.getString("partner_name"),
                    rs.getString("partner_mode"), rs.getString("endpoint_url"),
                    rs.getString("credentials_ref"), rs.getInt("lead_time_days"));
                // Carried out of the row mapper so the check below can see it
                // without a second query.
                boolean partnerActive = partnerId == null || rs.getBoolean("partner_active");
                if (!partnerActive) {
                    throw BusinessException.unprocessable("fulfilment.partner_inactive",
                        "Fulfilment partner " + rs.getString("partner_code")
                            + " is no longer active — reassign this warehouse before dispatching from it");
                }
                return new FulfilmentSource(rs.getObject("id", UUID.class), rs.getString("code"),
                    rs.getString("name"), rs.getString("fulfilment_mode"), partner);
            },
            warehouseId).stream().findFirst()
            .orElseThrow(() -> BusinessException.notFound("Warehouse", warehouseId.toString()));

        return source;
    }
}
