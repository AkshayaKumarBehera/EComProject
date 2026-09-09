package com.fashion.commerce.inventory.domain;

import com.fashion.commerce.inventory.api.WarehouseAdminService;
import com.fashion.commerce.inventory.persistence.WarehouseRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
class DefaultWarehouseAdminService implements WarehouseAdminService {

    private final WarehouseRepository warehouses;

    DefaultWarehouseAdminService(WarehouseRepository warehouses) { this.warehouses = warehouses; }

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
            w.isSourcingEnabled(), w.getSourcingPriority(), w.isActive());
    }
}
