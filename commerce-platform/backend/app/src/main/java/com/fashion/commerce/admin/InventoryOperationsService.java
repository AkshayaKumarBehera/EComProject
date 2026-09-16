package com.fashion.commerce.admin;

import com.fashion.commerce.inventory.api.FulfilmentPartnerAdminService;
import com.fashion.commerce.inventory.api.FulfilmentPartnerAdminService.PartnerDetails;
import com.fashion.commerce.inventory.api.FulfilmentPartnerAdminService.PartnerView;
import com.fashion.commerce.inventory.api.WarehouseAdminService;
import com.fashion.commerce.inventory.api.WarehouseAdminService.WarehouseDetails;
import com.fashion.commerce.inventory.api.WarehouseAdminService.WarehouseView;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Warehouse writes, audited — the same reason {@link MerchandisingService}
 * exists rather than a controller calling a module directly. Stock
 * movements (receive/count/safety-stock) stay on {@code MerchandisingService},
 * where they already lived before warehouse management existed; this is
 * warehouse configuration only, not stock.
 */
@Service
public class InventoryOperationsService {

    private final WarehouseAdminService warehouses;
    private final FulfilmentPartnerAdminService partners;
    private final StaffAudit audit;

    InventoryOperationsService(WarehouseAdminService warehouses,
                               FulfilmentPartnerAdminService partners, StaffAudit audit) {
        this.warehouses = warehouses;
        this.partners = partners;
        this.audit = audit;
    }

    // ------------------------------------------------- fulfilment partners

    public java.util.List<PartnerView> listFulfilmentPartners() {
        return partners.listAll();
    }

    @Transactional
    public PartnerView createFulfilmentPartner(String code, PartnerDetails details) {
        PartnerView created = partners.create(code, details);
        audit.record("FULFILMENT_PARTNER_CREATED", "FULFILMENT_PARTNER", code,
            Map.of("mode", details.mode(), "endpoint", details.endpointUrl()));
        return created;
    }

    @Transactional
    public PartnerView updateFulfilmentPartner(String code, PartnerDetails details) {
        PartnerView updated = partners.update(code, details);
        // The endpoint is audited on every edit: repointing a partner at a
        // different URL silently redirects every future parcel, and "when did
        // this change" is the first question when they stop arriving.
        audit.record("FULFILMENT_PARTNER_UPDATED", "FULFILMENT_PARTNER", code,
            Map.of("mode", details.mode(), "endpoint", details.endpointUrl()));
        return updated;
    }

    @Transactional
    public void deactivateFulfilmentPartner(String code) {
        partners.deactivate(code);
        audit.record("FULFILMENT_PARTNER_DEACTIVATED", "FULFILMENT_PARTNER", code, Map.of());
    }

    @Transactional
    public void activateFulfilmentPartner(String code) {
        partners.activate(code);
        audit.record("FULFILMENT_PARTNER_ACTIVATED", "FULFILMENT_PARTNER", code, Map.of());
    }

    @Transactional
    public WarehouseView assignFulfilmentSource(String warehouseCode, String fulfilmentMode,
                                                String partnerCode) {
        WarehouseView updated = warehouses.assignFulfilmentSource(warehouseCode, fulfilmentMode, partnerCode);
        Map<String, String> detail = new java.util.HashMap<>();
        detail.put("fulfilmentMode", fulfilmentMode);
        if (partnerCode != null) detail.put("partner", partnerCode);
        audit.record("WAREHOUSE_FULFILMENT_SOURCE_ASSIGNED", "WAREHOUSE", warehouseCode, detail);
        return updated;
    }

    @Transactional
    public WarehouseView createWarehouse(String code, String warehouseType, WarehouseDetails details) {
        WarehouseView created = warehouses.create(code, warehouseType, details);
        audit.record("WAREHOUSE_CREATED", "WAREHOUSE", code, Map.of("name", details.name()));
        return created;
    }

    @Transactional
    public void updateWarehouse(String code, WarehouseDetails details) {
        warehouses.update(code, details);
        audit.record("WAREHOUSE_UPDATED", "WAREHOUSE", code, Map.of("name", details.name()));
    }

    @Transactional
    public void activateWarehouse(String code) {
        warehouses.activate(code);
        audit.record("WAREHOUSE_ACTIVATED", "WAREHOUSE", code, Map.of());
    }

    @Transactional
    public void deactivateWarehouse(String code) {
        warehouses.deactivate(code);
        audit.record("WAREHOUSE_DEACTIVATED", "WAREHOUSE", code, Map.of());
    }
}
