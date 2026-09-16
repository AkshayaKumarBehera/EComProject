package com.fashion.commerce.inventory.domain;

import com.fashion.commerce.inventory.api.FulfilmentSource;
import com.fashion.commerce.inventory.api.WarehouseAdminService;
import com.fashion.commerce.inventory.persistence.WarehouseRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultWarehouseAdminService implements WarehouseAdminService {

    private final WarehouseRepository warehouses;
    /** Only for the fulfilment_partner lookups: that table has no entity, by design. */
    private final JdbcTemplate jdbc;

    DefaultWarehouseAdminService(WarehouseRepository warehouses, JdbcTemplate jdbc) {
        this.warehouses = warehouses;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WarehouseView> listAll() {
        return warehouses.findAll().stream()
            .sorted(Comparator.comparing(Warehouse::getCode))
            .map(this::toView)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WarehouseView> find(String code) {
        return warehouses.findByCode(code).map(this::toView);
    }

    @Override
    @Transactional
    public WarehouseView create(String code, String warehouseType, WarehouseDetails details) {
        warehouses.findByCode(code).ifPresent(w -> {
            throw BusinessException.conflict("warehouse.exists", "Warehouse " + code + " already exists");
        });
        Warehouse warehouse = new Warehouse(code, details.name(), warehouseType);
        applyDetails(warehouse, details);
        return toView(warehouses.save(warehouse));
    }

    @Override
    @Transactional
    public void update(String code, WarehouseDetails details) {
        applyDetails(require(code), details);
    }

    @Override
    @Transactional
    public void activate(String code) {
        require(code).activate();
    }

    @Override
    @Transactional
    public void deactivate(String code) {
        require(code).deactivate();
    }

    @Override
    @Transactional
    public WarehouseView assignFulfilmentSource(String code, String fulfilmentMode, String partnerCode) {
        Warehouse warehouse = require(code);
        boolean owned = FulfilmentSource.OWNED_DC.equals(fulfilmentMode);

        if (owned && partnerCode != null) {
            throw BusinessException.unprocessable("fulfilment.owned_has_no_partner",
                "An owned site dispatches in-house and cannot name a partner");
        }
        if (!owned && partnerCode == null) {
            throw BusinessException.unprocessable("fulfilment.partner_required",
                "A " + fulfilmentMode + " site must name the partner that fulfils it");
        }

        UUID partnerId = null;
        if (!owned) {
            var partner = jdbc.query(
                "SELECT id, mode, active FROM fulfilment_partner WHERE code = ?",
                (rs, n) -> new Object[] { rs.getObject("id", UUID.class), rs.getString("mode"),
                                          rs.getBoolean("active") },
                partnerCode).stream().findFirst()
                .orElseThrow(() -> BusinessException.notFound("FulfilmentPartner", partnerCode));

            // A 3PL site pointed at a vendor row would dispatch over the wrong
            // contract and fail at the partner's end, not ours — caught here.
            if (!fulfilmentMode.equals(partner[1])) {
                throw BusinessException.unprocessable("fulfilment.partner_mode_mismatch",
                    "Partner %s is a %s and cannot serve a %s site"
                        .formatted(partnerCode, partner[1], fulfilmentMode));
            }
            if (!Boolean.TRUE.equals(partner[2])) {
                throw BusinessException.unprocessable("fulfilment.partner_inactive",
                    "Partner " + partnerCode + " is not active");
            }
            partnerId = (UUID) partner[0];
        }

        warehouse.assignFulfilmentSource(fulfilmentMode, partnerId);
        return toView(warehouse);
    }

    private void applyDetails(Warehouse warehouse, WarehouseDetails details) {
        warehouse.rename(details.name(), details.displayName());
        warehouse.setAddress(details.line1(), details.line2(), details.city(), details.state(),
            details.stateCode(), details.postalCode(), details.country(), details.phone());
        warehouse.setCapabilities(details.pickupEnabled(), details.shipsOrders(),
            details.sourcingEnabled(), details.sourcingPriority());
    }

    private Warehouse require(String code) {
        return warehouses.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Warehouse", code));
    }

    private WarehouseView toView(Warehouse w) {
        return new WarehouseView(w.getId(), w.getCode(), w.getName(), w.getDisplayName(),
            w.getWarehouseType(), w.isPickupEnabled(), w.isShipsOrders(), w.getLine1(), w.getLine2(),
            w.getCity(), w.getState(), w.getStateCode(), w.getPostalCode(), w.getCountry(), w.getPhone(),
            w.isSourcingEnabled(), w.getSourcingPriority(), w.getFulfilmentMode(),
            partnerCodeOf(w.getFulfilmentPartnerId()), w.isActive());
    }

    private String partnerCodeOf(UUID partnerId) {
        if (partnerId == null) return null;
        return jdbc.query("SELECT code FROM fulfilment_partner WHERE id = ?",
            (rs, n) -> rs.getString("code"), partnerId).stream().findFirst().orElse(null);
    }
}
