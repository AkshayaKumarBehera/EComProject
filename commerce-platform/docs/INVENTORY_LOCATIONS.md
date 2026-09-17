# Inventory locations

The platform's inventory model is:

```text
Product → ProductVariant (SKU) → StockLevel → InventoryLocation
```

`warehouse` is the established physical inventory-location table. Its
`warehouse_type` makes the location type explicit:

- `RETAIL_STORE` — stock held at a physical shop, including pickup stock.
- `DISTRIBUTION_CENTER` — a warehouse / fulfilment center.
- `DARK_STORE` — a local delivery-only site.
- `PARTNER_3PL` — a partner-operated fulfilment site.

This preserves one stock, reservation, movement, and sourcing model across all
physical locations. The `InventoryLocationDirectory` API gives new code a
location-neutral vocabulary while existing warehouse APIs remain compatible.

`store` is a sales channel and `store_location` is the customer-facing shop
record. `store_location_inventory_location` optionally links a shop to its
`RETAIL_STORE` inventory location. It is intentionally not inferred from an
address: operators must explicitly decide which stock-holding site serves a
shop.
