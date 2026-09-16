package com.fashion.commerce.inventory.domain;

import com.fashion.commerce.inventory.api.FulfilmentPartnerAdminService;
import com.fashion.commerce.inventory.api.FulfilmentSource;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
class DefaultFulfilmentPartnerAdminService implements FulfilmentPartnerAdminService {

    /** OWNED_DC is deliberately absent: an owned site has nobody to call. */
    private static final Set<String> PARTNER_MODES =
        Set.of(FulfilmentSource.THIRD_PARTY_3PL, FulfilmentSource.DROP_SHIP_VENDOR);

    private static final String SELECT = """
        SELECT id, code, name, mode, endpoint_url, credentials_ref, lead_time_days, active
          FROM fulfilment_partner
        """;

    private final JdbcTemplate jdbc;

    DefaultFulfilmentPartnerAdminService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    @Transactional(readOnly = true)
    public List<PartnerView> listAll() {
        return jdbc.query(SELECT + " ORDER BY code", this::map);
    }

    @Override
    @Transactional
    public PartnerView create(String code, PartnerDetails details) {
        requireMode(details.mode());
        Integer existing = jdbc.queryForObject(
            "SELECT count(*) FROM fulfilment_partner WHERE code = ?", Integer.class, code);
        if (existing != null && existing > 0) {
            throw BusinessException.conflict("fulfilment.partner_exists",
                "A fulfilment partner with code " + code + " already exists");
        }
        jdbc.update("""
            INSERT INTO fulfilment_partner (code, name, mode, endpoint_url, credentials_ref, lead_time_days)
            VALUES (?, ?, ?, ?, ?, ?)
            """, code, details.name(), details.mode(), details.endpointUrl(),
            details.credentialsRef(), details.leadTimeDays());
        return require(code);
    }

    @Override
    @Transactional
    public PartnerView update(String code, PartnerDetails details) {
        requireMode(details.mode());
        int changed = jdbc.update("""
            UPDATE fulfilment_partner
               SET name = ?, mode = ?, endpoint_url = ?, credentials_ref = ?,
                   lead_time_days = ?, updated_at = now()
             WHERE code = ?
            """, details.name(), details.mode(), details.endpointUrl(), details.credentialsRef(),
            details.leadTimeDays(), code);
        if (changed == 0) throw BusinessException.notFound("FulfilmentPartner", code);
        return require(code);
    }

    @Override
    @Transactional
    public void deactivate(String code) {
        PartnerView partner = require(code);
        Integer sites = jdbc.queryForObject(
            "SELECT count(*) FROM warehouse WHERE fulfilment_partner_id = ? AND active",
            Integer.class, partner.id());
        if (sites != null && sites > 0) {
            throw BusinessException.conflict("fulfilment.partner_in_use",
                "%d active warehouse(s) still dispatch through %s — repoint them first"
                    .formatted(sites, code));
        }
        jdbc.update("UPDATE fulfilment_partner SET active = FALSE, updated_at = now() WHERE code = ?", code);
    }

    @Override
    @Transactional
    public void activate(String code) {
        require(code);
        jdbc.update("UPDATE fulfilment_partner SET active = TRUE, updated_at = now() WHERE code = ?", code);
    }

    private void requireMode(String mode) {
        if (!PARTNER_MODES.contains(mode)) {
            throw BusinessException.unprocessable("fulfilment.partner_mode_invalid",
                "A fulfilment partner is either " + FulfilmentSource.THIRD_PARTY_3PL
                    + " or " + FulfilmentSource.DROP_SHIP_VENDOR);
        }
    }

    private PartnerView require(String code) {
        return jdbc.query(SELECT + " WHERE code = ?", this::map, code).stream().findFirst()
            .orElseThrow(() -> BusinessException.notFound("FulfilmentPartner", code));
    }

    private PartnerView map(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        return new PartnerView(rs.getObject("id", UUID.class), rs.getString("code"),
            rs.getString("name"), rs.getString("mode"), rs.getString("endpoint_url"),
            rs.getString("credentials_ref"), rs.getInt("lead_time_days"), rs.getBoolean("active"));
    }
}
