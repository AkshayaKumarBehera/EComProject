package com.fashion.commerce.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * A fulfilment location — a distribution centre, dark store or retail
 * outlet (a retail outlet IS a warehouse with {@code warehouseType =
 * 'RETAIL_STORE'}; see the V1 migration's own note on that split). Never a
 * sales channel — that is {@code Store}'s job.
 *
 * <p>{@link com.fashion.commerce.inventory.api.WarehouseDirectory} stays the
 * read-only JDBC path every fulfilment-adjacent module reads through, for
 * the same reason {@code StoreDirectory} does: exposing a mutable entity
 * there would let any request-serving module edit fulfilment topology as a
 * side effect. This entity exists only for the admin write path (see
 * {@code WarehouseAdminService}). Only the fields an admin screen edits are
 * mapped — geo coordinates, GST registration linkage and the sourcing
 * scorer's tuning fields (reliability score, temporary sourcing ban) are
 * real schema but no screen needs to write them yet.
 */
@Entity
@Table(name = "warehouse")
public class Warehouse {

    @Id
    @GeneratedValue
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    /** Commercial tenant root; the warehouse remains the stock-owning location. */
    @Column(name = "organization_id")
    private UUID organizationId;

    @Column(name = "code", nullable = false, unique = true, length = 60)
    private String code;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "display_name", length = 160)
    private String displayName;

    @Column(name = "warehouse_type", nullable = false, length = 30)
    private String warehouseType = "DISTRIBUTION_CENTER";

    @Column(name = "pickup_enabled", nullable = false)
    private boolean pickupEnabled;

    @Column(name = "ships_orders", nullable = false)
    private boolean shipsOrders = true;

    @Column(name = "line1", length = 200)
    private String line1;

    @Column(name = "line2", length = 200)
    private String line2;

    @Column(name = "city", length = 80)
    private String city;

    @Column(name = "state", length = 80)
    private String state;

    @Column(name = "state_code", length = 2)
    private String stateCode;

    @Column(name = "postal_code", length = 10)
    private String postalCode;

    @Column(name = "country", nullable = false, length = 2)
    private String country = "IN";

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "sourcing_enabled", nullable = false)
    private boolean sourcingEnabled = true;

    @Column(name = "sourcing_priority", nullable = false)
    private int sourcingPriority;

    // Who dispatches from here, and over what interface — distinct from
    // warehouseType, which is what kind of building it is. An owned DC and a
    // 3PL-run DC are both DISTRIBUTION_CENTER; only the second needs a call.
    @Column(name = "fulfilment_mode", nullable = false, length = 20)
    private String fulfilmentMode = "OWNED_DC";

    @Column(name = "fulfilment_partner_id")
    private UUID fulfilmentPartnerId;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected Warehouse() {}

    public Warehouse(String code, String name, String warehouseType) {
        this.code = code;
        this.name = name;
        this.warehouseType = warehouseType;
    }

    public UUID getId() { return id; }
    public UUID getOrganizationId() { return organizationId; }
    public void assignOrganization(UUID organizationId) { this.organizationId = organizationId; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDisplayName() { return displayName; }
    public String getWarehouseType() { return warehouseType; }
    public String getFulfilmentMode() { return fulfilmentMode; }
    public UUID getFulfilmentPartnerId() { return fulfilmentPartnerId; }

    /**
     * Points this site at a fulfilment source. An owned site has no partner;
     * a 3PL or vendor site must have one — the database enforces that pairing
     * (V27's warehouse_partner_matches_mode), so the two always move together
     * rather than as separate setters that could be called half-way.
     */
    public void assignFulfilmentSource(String fulfilmentMode, UUID fulfilmentPartnerId) {
        this.fulfilmentMode = fulfilmentMode;
        this.fulfilmentPartnerId = fulfilmentPartnerId;
    }
    public boolean isPickupEnabled() { return pickupEnabled; }
    public boolean isShipsOrders() { return shipsOrders; }
    public String getLine1() { return line1; }
    public String getLine2() { return line2; }
    public String getCity() { return city; }
    public String getState() { return state; }
    public String getStateCode() { return stateCode; }
    public String getPostalCode() { return postalCode; }
    public String getCountry() { return country; }
    public String getPhone() { return phone; }
    public boolean isSourcingEnabled() { return sourcingEnabled; }
    public int getSourcingPriority() { return sourcingPriority; }
    public boolean isActive() { return active; }

    public void rename(String name, String displayName) {
        this.name = name;
        this.displayName = displayName;
    }

    public void setAddress(String line1, String line2, String city, String state,
                           String stateCode, String postalCode, String country, String phone) {
        this.line1 = line1;
        this.line2 = line2;
        this.city = city;
        this.state = state;
        this.stateCode = stateCode;
        this.postalCode = postalCode;
        this.country = country;
        this.phone = phone;
    }

    public void setCapabilities(boolean pickupEnabled, boolean shipsOrders,
                                boolean sourcingEnabled, int sourcingPriority) {
        this.pickupEnabled = pickupEnabled;
        this.shipsOrders = shipsOrders;
        this.sourcingEnabled = sourcingEnabled;
        this.sourcingPriority = sourcingPriority;
    }

    public void activate() { this.active = true; }
    public void deactivate() { this.active = false; }
}
