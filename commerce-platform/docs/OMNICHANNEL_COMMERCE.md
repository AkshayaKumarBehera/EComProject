# Omnichannel commerce model

The platform uses one inventory model for every physical location:

```text
Organization
├── Brand(s)
├── Store(s)                 sales/storefront context
└── Inventory locations
    ├── Retail store          warehouse_type = RETAIL_STORE
    ├── Warehouse             warehouse_type = DISTRIBUTION_CENTER
    └── Fulfilment centre     warehouse_type = DARK_STORE or PARTNER_3PL
```

`store_location` is the customer-facing address and operating-hours record.
When that location holds stock, `store_location_inventory_location` links it
one-to-one to a `warehouse` record. `stock_level` is therefore always keyed by
`product_variant` (SKU) and `warehouse` (inventory location), with reservations
and movement history using the same location key.

## Availability and sourcing

`store_warehouse` assigns the locations a sales store may use. The inventory
service calculates available-to-promise as `on_hand - reserved - safety_stock`,
clamped per location before aggregation. This provides:

- online availability across all assigned sourcing locations;
- per-location availability and distance-ordered pickup points; and
- DC-first sourcing with a retail store fallback for delivery orders.

## Fulfilment flows

- **Ship from warehouse:** delivery checkout selects the configured eligible
  source. The consignment carries the actual source location and is dispatched
  to a carrier or fulfilment partner.
- **Buy online, pick up in store:** checkout sends `fulfilmentType: PICKUP` and
  a `pickupWarehouseId`. The order validates that the selected assigned location
  is pickup-enabled and can fulfil every line, then reserves that exact location.
  The fulfilment state path is `PICKED → READY_FOR_PICKUP → PICKED_UP`.
- **Ship from store:** a `RETAIL_STORE` location with `ships_orders=true` is an
  eligible delivery source. It can be selected after DCs by configured priority
  and dispatched through the same consignment/courier integration.
- **Same-day delivery:** `SameDayDeliveryService` defines the eligibility
  boundary for a nearby retail location. An implementation must require one
  store to hold every requested SKU, and apply the store's service radius,
  order cut-off and local-courier capacity before offering the promise. It is
  not inferred from aggregated online stock.
- **Return online to store:** staff call `POST /admin/v1/returns/{code}/received`
  with `{ "warehouseId": "…" }` for the retail inventory location that accepted
  the item. Central OMS continues the normal inspection/refund flow and restocks
  passed lines at that received location. Omitting the field preserves the
  previous warehouse-return behaviour.

The organization ownership fields are intentionally nullable for this migration:
existing installations must assign their current brands, stores and locations to
their real organization explicitly, instead of receiving an invented tenant.
