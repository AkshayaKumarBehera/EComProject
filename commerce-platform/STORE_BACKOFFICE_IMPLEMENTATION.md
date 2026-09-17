# Store Backoffice implementation

## Reference availability

The supplied attachment contains the written Store Management specification but
no screenshot/image files. Consequently, screenshot-by-screenshot visual
analysis and pixel comparison are currently **blocked by missing references**.
The UI mapping below uses the existing Backoffice design system as the only
available visual source. No unsupported visual language is introduced.

When screenshots are supplied, Phase 7 must compare each viewport against this
document and record any intentional deviation.

## Current implementation and gap analysis

| Capability | Current state | Remaining work |
| --- | --- | --- |
| Store list/create/edit | Server-paged name/code search, status/country filters, sorting, create/edit and CSV export implemented | Brand/region/relationship filters, saved views and column visibility |
| Store details | Tabbed page with lifecycle actions and typed tax/checkout configuration implemented | Remaining business fields, completeness panel and all relationship tabs |
| Websites per Store | Separate entity and paged nested list | Global list, filtering, duplicate/delete, primary channel |
| Website details | General, domains, catalog publication, language, currency, payment, delivery, audit | Tax, inventory, content, search, typed configuration, full SEO |
| Locations | CRUD and primary location | Billing/fulfilment flags, status lifecycle |
| Channels | CRUD, primary, status | Website-channel assignment and sales-channel flag |
| Catalog | Product visibility per Store/Website | First-class catalog/version assignment and default rules |
| Warehouses | Store assignment and sourcing priority | Default flag and Website-specific assignments |
| Payment/delivery | Website methods implemented | Store-level defaults and override/inheritance presentation |
| Promotions | Store assignment implemented | Website assignment, enabled flag and priority |
| Audit | Central immutable staff audit exists | Entity-scoped detail DTO with before/after, IP, request ID and result |
| Authorization | Backend role rules and frontend route roles | Fine-grained permission vocabulary and per-action UI checks |
| Optimistic locking | Store and Website updates | Standard conflict codes and all relationship/config updates |
| Activation validation | Store checks active Website/channel, supported defaults, and checkout warehouse/payment/delivery; Website has baseline validation | Catalog and the later typed Website configuration policies |
| Bulk/export | Store selection, activate/deactivate/archive, refresh and page CSV exist | Server bulk endpoint, saved views, full-result asynchronous export and Website equivalents |

## Available UI reference mapping

The Backoffice shell provides the page header, sidebar, breadcrumbs/top bar,
cards, tabs, data grid, pagination, confirmation dialog, toast, loading and
error components. Store pages must reuse these primitives:

- `DataGridComponent`: dense tables, selection, sorting and pagination.
- `TabsComponent`: Store and Website detail navigation.
- `ConfirmationService`: archive/remove/deactivation confirmation.
- `NotificationService`: success and error feedback.
- `LoadingIndicatorComponent` and `ErrorStateComponent`: asynchronous states.
- design tokens in `src/theme/admin/tokens.scss`: spacing, colors and type scale.

Current Store list hierarchy is page title/description/actions followed by one
card containing the data grid. Current detail screens use a header action group,
horizontal tabs, section cards and inline forms. Responsive rules must preserve
action wrapping, horizontal tab/table scrolling and single-column form collapse.

## Domain model

```text
Organization
└── Store (commerce operating context)
    ├── Website(s) (customer-facing storefronts)
    │   ├── domains
    │   ├── languages / currencies
    │   ├── catalog visibility
    │   ├── payment / delivery methods
    │   └── typed storefront configuration
    ├── StoreLocation(s) (physical/operational addresses)
    ├── StoreChannel(s) (digital/sales channels)
    ├── warehouse assignments (inventory locations)
    └── promotion assignments
```

`StoreLocation` and `Warehouse` remain separate. A retail outlet that holds
stock links its StoreLocation to one RETAIL_STORE inventory location through
`store_location_inventory_location`.

## Store-versus-Website field ownership

| Concern | Store owns | Website owns |
| --- | --- | --- |
| Identity | code, name, brand, organization, store type/status | code, name, website type/status, owning Store |
| Region | operating country/region/timezone | storefront country/region/timezone override |
| Localization | supported/default language and currency | independently enabled/default subset |
| URL | optional corporate/store URL | domains, base/secure URL, URL strategy |
| Channel | available Store channels and primary channel | assigned primary customer-facing channel |
| Catalog | available/default commercial catalog | assigned/default catalog version and publication |
| Inventory | available/default warehouses and sourcing order | fulfilment subset/default/availability policy |
| Checkout | Store policy defaults | checkout/guest/registration flags and overrides |
| Payment/delivery | methods allowed by Store | enabled/default ordered methods for storefront |
| Tax | legal/Store tax policy defaults | storefront presentation/calculation override |
| Content/search/SEO | shared operational defaults | customer-facing content, index and SEO configuration |

## Configuration precedence

1. Website explicit typed value.
2. Owning Store typed default.
3. Platform/environment default.

Collections use intersection rather than replacement where safety matters:
Website currencies, languages, warehouses, payment methods and delivery methods
must be enabled by the Store before the Website can enable them. Removing an
active Store default is refused while a Website depends on it. Resolved values
must be shown as `Website override`, `Inherited from Store`, or `Platform default`.

## Lifecycle and activation

Store and Website lifecycle: `DRAFT → ACTIVE ↔ INACTIVE → ARCHIVED`. ARCHIVED is
terminal for ordinary operators. Deactivation is always permitted. Activation
is refused with a list of all incomplete requirements, not one error at a time.

The implemented Store activation boundary currently requires supported default
language/currency assignments, an active Website, an active customer-facing
channel, and—when an active Website enables checkout—an active Store warehouse
plus enabled Website payment and delivery methods. Brand, catalog, and later
typed configuration checks remain gated on those models being introduced.

Website activation requires identity/Store/type, a unique verified primary
domain and valid URL, active primary channel, valid published catalog version,
supported defaults, region/timezone, and complete payment, delivery, tax,
inventory, content and mandatory SEO configuration.

## API conventions

The current repository uses `/admin/v1`; the supplied `/api/admin/v1` is treated
as an edge/proxy prefix, not duplicated inside Spring controllers. Collection
responses use `{ data, page }`, zero-based pages, bounded sizes and explicit sort
fields. Controllers expose DTOs only. Validation and lifecycle rules stay in
Store application/domain services. Conflict responses use stable codes
`STORE_VERSION_CONFLICT` and `WEBSITE_VERSION_CONFLICT`.

## Permission matrix

Read operations use `*_VIEW`; mutations use the closest `*_MANAGE`, `*_EDIT` or
lifecycle permission. Backend checks are authoritative. Frontend permissions
control route visibility, tabs, buttons and menus only. ADMIN receives all Store
and Website permissions; STORE_MANAGER receives operational management without
hard deletion or authorization management. Merchandising roles receive only the
catalog/promotion permissions already granted to them.

## Audit events

All changes pass through `StoreOperationsService`, where the business write and
immutable audit record share one transaction. Required events cover create,
update, status, archive, duplicate and each relationship/configuration change.
Audit reads are entity-scoped; ordinary administrators have no update/delete API.

## Database changes strategy

- Extend Store/Website with typed nullable columns first, backfill, then enforce
  required constraints at activation boundaries.
- Use relationship tables for catalogs, channels, warehouses, methods and
  promotions; never serialize relationships into configuration JSON.
- Add indexes for status, brand, region, updated time and list-filter joins.
- Keep `row_version` as the optimistic-lock token.
- Add typed one-to-one Website configuration tables only when a cohesive group
  cannot live naturally on Website itself.

## Phased plan

1. Finish Store list/details/create/edit, lifecycle, pagination/filtering,
   authorization and activation completeness.
2. Finish Website list/details/create/edit, lifecycle, domain rules and
   completeness presentation.
3. Finish Locations, Channels, Catalogs, Languages and Currencies.
4. Finish Warehouses, Payment, Delivery and Promotions.
5. Add typed Store/Website configuration for Tax, Inventory, Content, Search and SEO.
6. Add entity audit views, bulk lifecycle actions, export and preview.
7. Perform screenshot visual refinement, accessibility, responsive and performance checks.

## Test coverage

Existing integration coverage includes Website lifecycle, optimistic conflict,
duplicate domains, multi-domain management, localization defaults, catalog
publication, locations, channels, warehouses, payment/delivery and promotions.
Each remaining phase must add service, controller, authorization, validation,
concurrency and Angular component/service tests. Visual regression remains
blocked until screenshots are supplied.

## Implemented in Phase 1

- Added the `DRAFT`, `ACTIVE`, `INACTIVE`, and terminal `ARCHIVED` Store lifecycle
  while retaining `active` as the request-path projection.
- New Stores start in `DRAFT`; their default locale and currency assignments are
  created transactionally.
- Added case-insensitive Store code/name uniqueness, request validation,
  optimistic edit behavior, draft-only deletion, duplication, status changes,
  server paging/search/filter/sort, website counts, and lifecycle audit events.
- Updated the Store list and details UI with server paging, filters, sort,
  refresh, lifecycle badges/actions, bulk archive confirmation, and draft deletion.
- Added integration coverage for draft creation, paged filtering, duplication,
  deletion, terminal archival, and incomplete activation refusal.

## Known limitations

- No screenshots were supplied, so screenshot-specific labels, exact field
  ordering, iconography, dimensions and responsive breakpoints are unknown.
- Store keeps the legacy `active` boolean intentionally as a projection of the
  full lifecycle for existing storefront queries.
- Store listing is server-paged but does not yet have filters whose underlying
  Store relationships/fields (brand, region, default catalog) are not modeled.
- Several tabs are explicitly marked coming soon.
- Fine-grained permissions are not yet enforced independently of roles.
- Storefront completeness is only validated for currently modeled operational
  dependencies; catalog/content/search/SEO checks await their typed models.
- Angular type-checking passes. The Angular bundler aborts without diagnostics
  in this host environment under both Node 26.8.1 and bundled Node 24.19.0.

## Future improvements

Saved views, asynchronous large exports, configurable visual regression in CI,
domain DNS verification, search reindex progress, storefront preview tokens and
event-driven cache invalidation should follow the required phases rather than be
mixed into the core lifecycle implementation.
