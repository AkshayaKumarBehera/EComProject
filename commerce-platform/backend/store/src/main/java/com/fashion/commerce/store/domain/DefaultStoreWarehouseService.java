package com.fashion.commerce.store.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.StoreWarehouseService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
class DefaultStoreWarehouseService implements StoreWarehouseService {

    private static final String SELECT = """
        SELECT sw.store_id, sw.warehouse_id, w.code, w.name, sw.priority
          FROM store_warehouse sw JOIN warehouse w ON w.id = sw.warehouse_id
        """;

    private final JdbcTemplate jdbc;

    DefaultStoreWarehouseService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WarehouseRef> availableWarehouses() {
        return jdbc.query("SELECT id, code, name, warehouse_type, active FROM warehouse ORDER BY code",
            (rs, n) -> new WarehouseRef(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getString("warehouse_type"), rs.getBoolean("active")));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentView> listByStore(UUID storeId) {
        return jdbc.query(SELECT + " WHERE sw.store_id = ? ORDER BY sw.priority DESC, w.code", this::mapRow, storeId);
    }

    @Override
    @Transactional
    public AssignmentView assign(UUID storeId, UUID warehouseId) {
        Integer existing = jdbc.queryForObject(
            "SELECT count(*) FROM store_warehouse WHERE store_id = ? AND warehouse_id = ?",
            Integer.class, storeId, warehouseId);
        if (existing != null && existing > 0) {
            throw BusinessException.conflict("store.warehouse_already_assigned",
                "This warehouse is already assigned to this store");
        }
        jdbc.update("INSERT INTO store_warehouse (store_id, warehouse_id) VALUES (?, ?)", storeId, warehouseId);
        return require(storeId, warehouseId);
    }

    @Override
    @Transactional
    public void unassign(UUID storeId, UUID warehouseId) {
        int updated = jdbc.update("DELETE FROM store_warehouse WHERE store_id = ? AND warehouse_id = ?",
            storeId, warehouseId);
        if (updated == 0) throw BusinessException.notFound("StoreWarehouse", storeId + "/" + warehouseId);
    }

    @Override
    @Transactional
    public AssignmentView setPriority(UUID storeId, UUID warehouseId, int priority) {
        int updated = jdbc.update("UPDATE store_warehouse SET priority = ? WHERE store_id = ? AND warehouse_id = ?",
            priority, storeId, warehouseId);
        if (updated == 0) throw BusinessException.notFound("StoreWarehouse", storeId + "/" + warehouseId);
        return require(storeId, warehouseId);
    }

    private AssignmentView require(UUID storeId, UUID warehouseId) {
        return jdbc.query(SELECT + " WHERE sw.store_id = ? AND sw.warehouse_id = ?", this::mapRow, storeId, warehouseId)
            .stream().findFirst()
            .orElseThrow(() -> BusinessException.notFound("StoreWarehouse", storeId + "/" + warehouseId));
    }

    private AssignmentView mapRow(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        return new AssignmentView(rs.getObject("store_id", UUID.class), rs.getObject("warehouse_id", UUID.class),
            rs.getString("code"), rs.getString("name"), rs.getInt("priority"));
    }
}
