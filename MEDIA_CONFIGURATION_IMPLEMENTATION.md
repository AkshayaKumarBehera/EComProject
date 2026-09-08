# Media Management & Configurable Media URLs — Implementation Notes

This document covers the media management refactor: promoting media from a
catalog-local, local-disk-only afterthought into its own bounded context
(`commerce-platform/media`) with pluggable storage providers, generated image
variants, a searchable library, polymorphic assignment (product/category/
brand), and administrator-configurable storage/URL settings with versioning,
optimistic locking, and audit logging.

## 1. Architecture

```
commerce-platform/media/          new Gradle module — the bounded context
  api/       MediaAssetService, MediaConfigurationService, MediaUrlResolver,
             StorageProvider, MalwareScanner — the only types other modules
             may depend on (enforced by ModuleBoundaryTest)
  domain/    MediaAsset, MediaVariant, MediaAssignment, MediaConfiguration,
             MediaVariantSetting entities; LocalStorageProvider,
             S3StorageProvider, StorageProviderRegistry;
             MediaValidationService, MediaVariantService,
             MediaVariantGenerationHandler (+ MediaVariantPersistence),
             DefaultMediaConfigurationService, MediaConfigurationCache,
             DefaultMediaUrlResolver, LocalMediaResourceConfiguration
  persistence/  Spring Data repositories

apps/backoffice/src/app/media/    Media Library, Details, Settings, Audit
apps/storefront/src/app/shared/responsive-media/   ResponsiveMediaComponent
```

**Compatibility guarantee.** `catalog.api.MediaService` / `MediaUploadService`
/ `MediaUrls` / `MediaView` are unchanged in shape (one additive field on
`MediaView`, see §5). Their implementations in `catalog.domain` are now thin
adapters over `media.api`, so `search`, the storefront's OCC/product
controllers, and the pre-existing admin upload widget on the product-edit
page all kept working without modification.

**Why controllers live in `app`, not in `commerce-platform/media`.** Every
existing admin surface in this codebase (`CatalogAdminController`,
`PromotionAdminController`, …) lives under `app/.../admin/web/`, backed by a
same-package `*OperationsService` facade that wraps the domain module's
`api` calls with a `StaffAudit` record. `MediaAdminController` and
`MediaConfigurationController` follow that exact shape. `ModuleBoundaryTest`
already forbids a business module from exposing entities through `web` or
letting a controller touch `persistence` directly — putting controllers
inside `media` would need those rules relaxed for no benefit.

## 2. Configuration properties

Application-configuration defaults (`media.*`, `MediaProperties`, bound via
`@ConfigurationProperties(prefix = "media")` — see `application.yml`):

```yaml
media:
  storage:
    provider: local                # local | s3
    local:
      root-directory: ./media-storage
    s3:
      bucket:
      region:
      endpoint-override:           # LocalStack/testing only — leave unset for real AWS
  url:
    base: http://localhost:8080/media
    cdn: ""
    public-base: ${MEDIA_URL_PUBLIC_BASE:...}
  paths:
    original: original
    thumbnail: thumbnail
    small: small
    medium: medium
    large: large
  upload:
    max-file-size: 50MB
    allowed-types: [image/jpeg, image/png, image/webp, image/svg+xml, video/mp4, application/pdf]
  image:
    variants:
      thumbnail: { width: 150, height: 150 }
      small:     { width: 320, height: 320 }
      medium:    { width: 768, height: 768 }
      large:     { width: 1440, height: 1440 }
```

Every key has a matching environment variable in `application.yml`
(`MEDIA_STORAGE_PROVIDER`, `MEDIA_LOCAL_ROOT`, `MEDIA_S3_BUCKET`,
`MEDIA_S3_REGION`, `MEDIA_S3_ENDPOINT_OVERRIDE`, `MEDIA_URL_BASE`,
`MEDIA_URL_CDN`, `MEDIA_URL_PUBLIC_BASE`). `storage.local`/`storage.s3` and
the `publicBase` Java-side fallback computation are additions beyond the
spec's own illustrative YAML — see the inline javadoc on `MediaProperties`
for why (a storage backend needs somewhere real to read/write; Spring's
`${a:${b}}` placeholder syntax does not fall back on a *blank* value, only
an *absent* one, so the CDN→base fallback is computed in Java instead).

S3 **credentials are never part of this application's configuration** — the
AWS SDK's own default credential chain (environment, IAM role, instance
profile) supplies them, so there is nothing secret in `MediaProperties` or
any API response.

## 3. Configuration precedence

```
Environment variables
        ↓
media.* application configuration (application.yml / application-<profile>.yml)
        ↓
media_configuration table (administrator override — only non-null fields apply)
        ↓
MediaConfigurationCache (resolved, effective, what every read path consults)
```

`DefaultMediaConfigurationService.merge()` walks each field: if the
administrator-managed row has a non-blank value, it wins and the field name
is added to `overriddenFields`; otherwise the `MediaProperties` value is
used. `variantSettings` merges per-variant-name rather than all-or-nothing:
an administrator can override just `thumbnail`'s dimensions and leave
small/medium/large on their defaults.

A single `media_configuration` row is seeded by migration V22 — production
never reaches a "no configuration exists yet" state, which matters for
optimistic locking (see §7).

## 4. Administrator configuration workflow

1. Backoffice → **Media Settings** loads `GET /admin/v1/media/configuration`
   (`MediaConfigurationView`, including `version` and `overriddenFields`).
2. Each field shows an **Override**/**Default** badge; "Reset to default"
   adds the field to `clearedFields` rather than guessing at the default
   value client-side.
3. **Validate** (`POST .../configuration/validate`) and **Test storage
   connection** (`POST .../configuration/test-connection`) run before
   saving, with no side effects.
4. Saving requires a non-blank **reason** and a confirmation dialog, then
   `PUT .../configuration` with `expectedVersion` from the loaded view.
5. A concurrent editor's write in between surfaces as HTTP 409; the screen
   shows a "reload and reapply" prompt rather than silently overwriting.
6. On success, the cache refreshes synchronously (still inside the same
   request) — the next `effective()` call, anywhere, sees the new value
   immediately, no restart.

## 5. URL resolution

`media.api.MediaUrlResolver` is the **only** place a storage key becomes a
URL — controllers, Angular components, and JPA entities never build one.

```
resolveOriginalUrl(ref)          = publicBaseUrl / originalPath  / ref.storageKey
resolveVariantUrl(ref, variant)  = publicBaseUrl / <variantPath> / ref.storageKey
```

Slashes are deduplicated by construction (`DefaultMediaUrlResolver.join`),
requesting an unsupported variant name throws `IllegalArgumentException`,
and every value comes from the cached effective configuration — never the
filesystem, never a hardcoded host.

**Existence is a separate concern from URL templating.** The resolver has
no idea whether a given variant was actually generated; `DefaultMediaAssetService.toView()`
checks each `MediaAsset`'s real `MediaVariant` rows and falls back to the
original's URL for anything not yet generated (or never generatable — see
§6). This is why `MediaAssetView.variantUrls` always has all five keys
populated, and why `variantDimensions` only lists the variants that are real.

`catalog.api.MediaView` gained an additive `variantUrls` map (the storefront's
`ResponsiveMediaComponent` reads it to render a real `<picture>`, art-directed
by viewport breakpoint rather than a pixel-width `srcset` — the backend
exposes variant *names*, not pixel widths). The single `url` field for
whatever format the caller asked for is unchanged.

Storage-key **layout** for a generated variant deliberately mirrors the
resolved URL (`{configuredPathSegment}/{originalStorageKey}` — e.g.
`thumbnail/product_image/<uuid>/shirt.jpg`), so the physical file location
and the URL a browser requests always agree. Renaming a path segment later
only affects *new* generation going forward, per §12.

## 6. Storage provider behavior

`StorageProviderRegistry` selects the active `StorageProvider` purely from
`media.storage.provider` — no business logic ever names `LocalStorageProvider`
or `S3StorageProvider` directly. Reads/deletes use the *asset's own*
`storageProvider` field (recorded at upload time), not necessarily the
currently-active one — an asset uploaded under `local` stays retrievable
even after an administrator switches the platform to `s3`.

- **LocalStorageProvider** writes under `media.storage.local.root-directory`.
  `LocalMediaResourceConfiguration` serves `/media/**` from that directory
  first, falling back to `classpath:/static/media/` — the seeded placeholder
  photography's home — on the same handler (see the commit history for why
  a *separate* handler would have silently 404'd every existing seeded image).
- **S3StorageProvider** uses the AWS SDK v2 `S3Client`, built lazily so a
  `local`-only deployment never even attempts to construct one.

Variant generation is **asynchronous via the existing outbox**
(`shared.outbox`), not a new `@Async`/message-broker mechanism: upload
enqueues a `MediaVariantGenerationRequested` event in the same transaction as
the `MediaAsset` row. `MediaVariantGenerationHandler` resizes with plain
`javax.imageio`/`Graphics2D` (no new dependency) and is idempotent —
`MediaAsset.putVariant` upserts by name, so outbox redelivery just
regenerates. After 5 failed attempts it gives up to `FAILED`; earlier
failures re-throw for the outbox's own exponential backoff.

**Disclosed limitation:** the JDK's bundled ImageIO plugins decode
JPEG/PNG/GIF/BMP but not WebP or SVG. A WebP/SVG upload stores and serves
correctly — it just never gets resized variants, and every variant URL for
it resolves to the original. Closing this means adding a WebP-capable
ImageIO plugin (e.g. TwelveMonkeys), a separate dependency decision.

**Malware scanning:** `MalwareScanner` is a real extensibility seam with a
no-op default (`NoOpMalwareScanner`, always reports clean). No AV engine
runs in this stack today; wiring one in is a one-class swap, not an upload-path
change.

## 7. Database schema (migration V22)

In-place rename + extend, not a parallel schema:

| Old | New | Notes |
|---|---|---|
| `media` | `media_asset` | + `media_type`, `file_name`, `alt_text`, `title`, `uploaded_by`, `status`, `storage_provider`, `size_bytes`, `checksum`, `updated_at`, `row_version` |
| `media_rendition` | `media_variant` | + `status`, `generated_at`, `retry_count`, timestamps, `row_version` (renamed `format` → `variant_name`) |
| `product_media` | `media_assignment` | + `target_type` (polymorphic — the old single-table FK to `product` is dropped), `is_primary`, timestamps, `row_version`; `usage` CHECK widened to include category/brand vocabulary (BANNER/ICON/LOGO) |
| — | `media_configuration` (new) | administrator overrides, one seeded row, `row_version` is the optimistic lock |
| — | `media_variant_setting` (new) | per-variant dimension overrides, child of `media_configuration` |

`category_media` and `review_media` are **dropped outright**: a full-repo
search found zero Java references to either — the same "provably unused,
cheaper to remove now" situation an earlier migration (V7) already handled
once for a duplicate outbox table. `brand.logo_media_id` and
`collection.hero_media_id` are left untouched (also unreferenced, but single
columns rather than a competing join table, and outside the three requested
assignment targets).

New permissions/role: `MEDIA_CONFIGURATION_MANAGE`, `MEDIA_ASSET_MANAGE`,
role `MEDIA_MANAGER`; `SUPER_ADMIN`/`CATALOG_MANAGER`/`CONTENT_MANAGER` (seeded
in V20, never wired to `StaffRoles.ALL` until now) become real, assignable
roles.

## 8. API endpoints

All under `/admin/v1/media` (see `MediaAdminController`,
`MediaConfigurationController`):

```
GET    /admin/v1/media                              search/filter
POST   /admin/v1/media                               upload (multipart)
GET    /admin/v1/media/{id}
PUT    /admin/v1/media/{id}                          update metadata
DELETE /admin/v1/media/{id}
POST   /admin/v1/media/{id}/replace                  replace content (multipart)
GET    /admin/v1/media/{id}/download

POST   /admin/v1/media/{id}/assign                   -> { assignmentId }
GET    /admin/v1/media/assignments?targetType&targetId
POST   /admin/v1/media/assignments/{id}/unassign
POST   /admin/v1/media/assignments/{id}/primary
POST   /admin/v1/media/reorder

GET    /admin/v1/media/configuration
PUT    /admin/v1/media/configuration
POST   /admin/v1/media/configuration/validate
POST   /admin/v1/media/configuration/test-connection
GET    /admin/v1/media/configuration/audit
```

The spec's own sketch names `/media/{id}/primary` and `/media/{id}/reorder`;
those are refined to assignment-scoped routes here because one media asset
can be assigned to several targets at once (a product *and* a category *and*
a brand), each with its own primary flag and gallery order — a media-id-scoped
route can't disambiguate which gallery is being reordered.

Full request/response shapes are in the generated OpenAPI document
(`/v3/api-docs` — see §14 for why that path itself requires the same access
this codebase already applies to every other route).

## 9. Permissions

| Route | Roles |
|---|---|
| `/admin/v1/media/configuration/**` | ADMIN, SUPER_ADMIN, MEDIA_MANAGER |
| `/admin/v1/media/**` (everything else) | ADMIN, SUPER_ADMIN, MEDIA_MANAGER, CATALOG_MANAGER, CONTENT_MANAGER, MERCHANDISER |

Enforced by role in `SecurityConfig`, matching this codebase's existing
convention everywhere else (V20's own migration comment states that rewiring
route checks to read permission codes at runtime is separate, deliberately
deferred follow-on work — not something this feature takes on unilaterally).
`MEDIA_CONFIGURATION_MANAGE`/`MEDIA_ASSET_MANAGE` are nonetheless seeded into
the `permission`/`role_permission` tables for data completeness, the same
way `PROMOTION_ACTIVATE` existed before its role was wired up.

## 10. Audit logging

Every mutation goes through `MediaOperationsService`, which wraps
`media.api` calls with `user.api.StaffAudit.record(...)` — the same
write-only trail every other admin facade in this codebase uses, queried
through the existing `StaffAuditQuery` read side. No bespoke audit
mechanism was built.

`MEDIA_CONFIGURATION_UPDATED` entries carry: reason, request id (from the
Phase 7 `RequestCorrelationFilter`'s MDC), IP address, previous/new
version, and the resulting `overriddenFields`. The Backoffice's own **Media
Configuration Audit** screen calls a dedicated
`GET /admin/v1/media/configuration/audit` (rather than reusing the general,
ADMIN-only `/admin/v1/audit`) specifically so a `MEDIA_MANAGER` who is *not*
a full ADMIN can see this history.

## 11. Cache invalidation

`MediaConfigurationCache` is a plain `AtomicReference` (no cache library —
matching `shared.ratelimit.RateLimitFilter`'s existing in-process style).
`DefaultMediaConfigurationService.update()` refreshes it synchronously
before returning, so the change is visible to the very next `effective()`
call anywhere in the process. There is no `@PostConstruct` warm-up — see the
inline javadoc on why (self-invocation between a bean's own methods
bypasses Spring's `@Transactional` proxy; the cache instead populates
lazily on the first externally-invoked, properly-transactional call).

In-flight uploads are unaffected by a configuration change mid-flight: each
request reads the cache once, and an upload already in progress keeps using
whatever it already read. Existing media URLs remain resolvable after a
path/CDN change, since the cache change only affects **new** resolutions —
files already written under an old path segment are not moved (see §12).

## 12. Testing

**Backend** (all green — `./gradlew test`): unit tests for
`MediaValidationService` (every rejection case), `DefaultMediaUrlResolver`
(slash dedup, CDN vs. local, unsupported-variant rejection),
`LocalStorageProvider`, `S3StorageProvider` (mocked `S3Client`, no real
bucket), `DefaultMediaConfigurationService` (precedence, optimistic-lock
conflict, validation, cache refresh). Integration tests against a real
Testcontainers Postgres: `MediaAssetIT` (upload → real async variant
generation via `OutboxDispatcher.drain()` → READY, search/filter,
assignment to all three target types, set-primary exclusivity, reorder,
byte-exact download), `MediaConfigurationIT` (precedence, concurrent-update
conflict, sequential updates, cache refresh, connectivity), and
`MediaAdminControllerIT` (HTTP-level permission boundary, 409 handling,
audit trail). `MediaAndReferencesIT` and `CatalogEventsIT` prove the
compatibility guarantee — the pre-existing gallery/fallback/event-announcement
behavior is unchanged from the caller's perspective.

**Frontend**: focused Vitest suites for `media-library.page` (rendering,
search, upload-failure reporting, delete confirmation),
`media-settings.page` (override-vs-default badges, no credential/path ever
rendered, required-reason guard, 409-conflict handling), and
`responsive-media` (breakpoint selection, fallback to original, alt/dimension
passthrough). Comprehensive coverage across the rest of the backoffice
remains a pre-existing gap (it had zero spec files before this feature)
that this work does not attempt to close.

**Two real bugs found only by testing, not by design review:**
- `OutboxEventProcessor.processOne` calls its own `runHandlers` by
  unqualified method call — self-invocation, which silently bypasses
  Spring's `@Transactional` proxy. Every *other* outbox handler in this
  codebase happens not to need a transaction of its own; this is the first
  one that mutates JPA entities directly, which surfaced the gap. Fixed by
  routing the actual read-mutate-save through `MediaVariantPersistence`, a
  separate, correctly-proxied bean.
- A `@DynamicPropertySource` lambda that called `Files.createTempDirectory`
  directly (rather than once, memoized) could hand out a different, empty
  directory on a later property resolution than the one that actually
  received an upload's bytes — fixed by computing the temp directory exactly
  once as a static field in `AbstractIntegrationTest`.

## 13. Deployment configuration

Local development: `media.storage.provider=local` (the default), files
under `./media-storage` relative to the app's working directory, served
back at `/media/**`.

Production with S3: set `MEDIA_STORAGE_PROVIDER=s3`, `MEDIA_S3_BUCKET`,
`MEDIA_S3_REGION`; leave credentials to the environment (IAM role/instance
profile) and `MEDIA_S3_ENDPOINT_OVERRIDE` unset. Point `MEDIA_URL_BASE`/
`MEDIA_URL_CDN` at the bucket's public URL or a CDN origin in front of it —
resolution logic does not change based on which provider is active.

Production HTTPS/SSRF checks: `MediaValidationService.validateConfiguredUrl`
requires `https` and rejects a host that resolves to a loopback/link-local/
site-local address, gated on `commerce.environment.name=prod` (the
environment-specific-configuration feature this session built alongside
this one) — a `local`/`dev`/`staging` deployment is not held to the same bar.

## 14. Rollback procedure

- **A bad configuration save**: use "reload and reapply" or simply issue
  another `PUT` clearing the offending field(s) (`clearedFields`) — every
  change is versioned and audited, so the exact prior state is visible in
  **Media Configuration Audit** even though the table itself only holds the
  current row.
- **The whole feature**: migration V22 is a rename-in-place, not a
  destructive drop of the underlying rows (`category_media`/`review_media`
  excepted — see §7 for why those were provably safe to drop outright). A
  Flyway `undo` is not provided (this project does not use paid Flyway
  Teams undo migrations elsewhere either); reverting the application code to
  the prior commit while leaving V22 applied is safe, since the renamed
  tables/columns are a superset of what the old code read.
- **`/v3/api-docs` access**: returns 403 today, the same as before this
  feature — Phase 7's "deny by default" hardening never added an exception
  for it, and this work does not change that deliberate, pre-existing
  access-control decision. OpenAPI generation itself was verified directly
  (bypassing the security filter chain in a test) to include every new path
  correctly.

## 15. Migration considerations

- Existing `media`/`media_rendition`/`product_media` rows survive V22
  unchanged in meaning (defaults: `media_type='PRODUCT_IMAGE'`,
  `status='READY'`, `target_type='PRODUCT'`), so every product's existing
  gallery renders identically after the upgrade with no backfill script.
- `MediaService.register`/`addRendition` (the two `catalog.api.MediaService`
  methods that accepted a caller-supplied, unvalidated storage key) now
  throw a clear `BusinessException` instead of silently trusting client
  input — a full-repo search confirmed neither had a real caller before this
  change (only reachable by calling the API directly), and accepting an
  unverified path was exactly the "do not trust client-provided paths" hole
  this refactor exists to close.
- Changing a path segment (e.g. `thumbnailPath`) via Media Settings affects
  **new** variant generation only; files already written under the old
  segment are not moved, matching the "do not automatically move existing
  files unless an explicit migration operation is requested" requirement.
  No such bulk-migration operation exists yet — it would be new, separate
  work if a deployment ever needs to actually rename storage layout for
  already-generated variants.
