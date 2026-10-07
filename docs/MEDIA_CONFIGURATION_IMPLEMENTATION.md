# Media Management & Configurable Media URLs — Implementation Notes

This document covers the media management refactor: promoting media from a
catalog-local, local-disk-only afterthought into its own bounded context
(`commerce-platform/backend/media`) with pluggable storage providers, generated image
variants, a searchable library, polymorphic assignment (product/category/
brand), and administrator-configurable storage/URL settings with versioning,
optimistic locking, and audit logging.

## 1. Architecture

```
commerce-platform/backend/media/  new Gradle module — the bounded context
  api/       MediaAssetService, MediaConfigurationService, MediaUrlResolver,
             StorageProvider, MalwareScanner — the only types other modules
             may depend on (enforced by ModuleBoundaryTest)
  domain/    MediaAsset, MediaVariant, MediaAssignment, MediaConfiguration,
             MediaVariantSetting entities; LocalStorageProvider,
             S3StorageProvider, StorageProviderRegistry;
             MediaValidationService, MediaVariantService,
             MediaVariantGenerationHandler (+ MediaVariantPersistence),
             DefaultMediaConfigurationService, MediaConfigurationCache,
             MediaConfigurationWarmer, DefaultMediaUrlResolver,
             LocalMediaServingController
  persistence/  Spring Data repositories

commerce-platform/backoffice/src/app/media/    Media Library, Details, Settings, Audit
commerce-platform/storefront/src/app/shared/responsive-media/   ResponsiveMediaComponent
```

**Compatibility guarantee.** `catalog.api.MediaService` / `MediaUploadService`
/ `MediaUrls` / `MediaView` are unchanged in shape (one additive field on
`MediaView`, see §5). Their implementations in `catalog.domain` are now thin
adapters over `media.api`, so `search`, the storefront's OCC/product
controllers, and the pre-existing admin upload widget on the product-edit
page all kept working without modification.

**Why controllers live in `app`, not in `commerce-platform/backend/media`.** Every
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

**Storage location is also an administrator override, not just an
environment default.** `media_configuration` (migration V23) carries four
additional nullable columns — `local_root_directory`, `s3_bucket`,
`s3_region`, `s3_endpoint_override` — so an administrator can repoint
storage to any local directory or S3 bucket/region from the Backoffice
**Media Settings** screen, at runtime, no redeploy. This is the mechanism
behind "point to local, S3, or a CDN URL, and change it whenever needed."
`local_root_directory` is a **deliberate, disclosed exception** to the rule
"never let an administrator configure an arbitrary filesystem path": the
trade was made explicitly so storage can actually be repointed without
touching environment variables, and is mitigated by
`MediaValidationService.validateLocalDirectory` — absolute path required, no
`..` traversal segments, and a deny-list of system roots (`/`, `/etc`,
`/bin`, `/usr`, `/System`, `/Windows`, `C:\`, etc.), all checked via
`Path.normalize()` rather than a naive string match.
`validateS3Bucket`/`validateS3Region` apply the real AWS naming rules
(`^[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]$` for a bucket, `^[a-z]{2}-[a-z]+-\d$`
for a region) so a typo is rejected at save time, not discovered on the
first upload. Credentials remain completely absent from this override the
same as from `MediaProperties` — the Settings screen has no field for them,
and `S3StorageProvider` still resolves credentials only through the AWS
SDK's own default chain.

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
2a. **Storage location** is its own card: a **Storage provider** dropdown
   (`local` / `s3`) switches which fields show — a single **Local storage
   directory** text field for `local`, or **S3 bucket** / **S3 region** /
   **S3 endpoint override** (LocalStack/testing only, with an inline hint)
   for `s3` — plus a standing hint that credentials are never entered on
   this screen.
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

Storage-key **layout**, for the original and every generated variant alike,
deliberately mirrors the resolved URL — `{configuredPathSegment}/{baseStorageKey}`,
e.g. `original/product_image/<uuid>/shirt.jpg` for the original itself and
`thumbnail/product_image/<uuid>/shirt.jpg` for its thumbnail — so the
physical file location and the URL a browser requests always agree.
`MediaAsset.storageKey` is only the opaque base identity, never itself a
real storage path; `DefaultMediaAssetService.originalStorageKey` and
`MediaVariantGenerationHandler.variantKey` both prepend the configured path
segment before touching a `StorageProvider`, and both must stay in that
convention — a mismatch here was exactly the bug a live curl test of the
*original* URL caught (variant URLs had always been curl-tested; the
original's own URL 404'd because, before this fix, only variants got a path
prefix and the original was written at the bare key). Renaming a path
segment later only affects *new* generation going forward, per §12.

## 6. Storage provider behavior

`StorageProviderRegistry` selects the active `StorageProvider` purely from
`media.storage.provider` — no business logic ever names `LocalStorageProvider`
or `S3StorageProvider` directly. Reads/deletes use the *asset's own*
`storageProvider` field (recorded at upload time), not necessarily the
currently-active one — an asset uploaded under `local` stays retrievable
even after an administrator switches the platform to `s3`.

- **LocalStorageProvider** writes under whatever `rootDirectory()` resolves
  to — the cached `MediaConfigurationCache` override if an administrator has
  set one, else `media.storage.local.root-directory`. **LocalMediaServingController**
  (a real `@RestController` at `/media/**`, not a `WebMvcConfigurer` static
  resource handler) serves from that same, always-current directory first,
  falling back to `classpath:/static/media/` — the seeded placeholder
  photography's home. A `WebMvcConfigurer`-registered static handler binds
  its filesystem location once at boot and cannot be repointed afterward,
  which would silently defeat the whole point of a runtime-editable local
  directory; a real controller re-reads `rootDirectory()` on every request
  instead, so a Settings save is visible to the very next request with no
  restart.

  Getting the request path right here is easy to get subtly wrong: Spring's
  `HandlerMapping.PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE` is relative to the
  *servlet* mapping, not to this controller's own `/media/**` pattern — with
  the dispatcher servlet mapped at `/`, it hands back the entire path,
  `/media` prefix included. Passing that unstripped into `Path.resolve()`
  makes it look absolute, which silently discards the storage root and
  404s every single request without ever throwing — exactly the bug this
  session found via a live curl test and fixed by extracting just the
  wildcard-matched suffix with `AntPathMatcher.extractPathWithinPattern`.
  **Disclosed limitation:** no HTTP byte-range (206 Partial Content) support
  — fine for images, a real gap for scrubbing through a large video.
- **S3StorageProvider** uses the AWS SDK v2 `S3Client`, built lazily so a
  `local`-only deployment never even attempts to construct one, and
  **rebuilt automatically whenever the effective region or endpoint
  override changes** — tracked via a `region|endpointOverride` string
  compared against what the cached client was last built from — so
  switching an administrator's S3 region takes effect on the next request,
  not just at the next restart.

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

## 7. Database schema (migrations V22–V23)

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

**V23** adds four nullable columns to `media_configuration` —
`local_root_directory VARCHAR(500)`, `s3_bucket VARCHAR(63)`,
`s3_region VARCHAR(50)`, `s3_endpoint_override VARCHAR(500)` — the storage-
location overrides described in §2. No backfill: null means "use the
`MediaProperties` default," which is exactly the pre-V23 behavior for every
existing row.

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
call anywhere in the process.

`DefaultMediaConfigurationService` itself has no `@PostConstruct` warm-up —
self-invoking its own `@Transactional effective()`/`refresh()` from inside
that same bean's construction would bypass Spring's proxy entirely and run
outside any transaction, failing the moment it touches the lazy
`variantSettings` collection. Instead, a separate bean,
**`MediaConfigurationWarmer`**, calls `MediaConfigurationService.effective()`
once on `ApplicationReadyEvent` — a genuine external, proxied call, so the
transaction (and the lazy collection) behaves exactly as it does for every
other caller. This warmer exists because `LocalStorageProvider` and
`S3StorageProvider` (now in the 3PIntegration module, reading it through
media's `ObjectStorageSettings` port) read `MediaConfigurationCache`, never this
service (to avoid a circular dependency back through
`StorageProviderRegistry`), and fall back to `MediaProperties`'s bare
defaults when the cache is still null. Without the warmer, a freshly
restarted server would silently ignore an administrator's persisted storage
override — reading and writing out of the *default* `./media-storage`
directory or default S3 settings — until some unrelated request happened to
call `effective()` first and populate the cache. This was a real,
live-verified bug this session: a restarted dev server kept serving 404s
for files that existed on disk, because it was looking in the properties
default directory while the files lived under the administrator's
configured override.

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
audit trail, local/S3 storage-location switching and validation, and —
critically — `every_advertised_url_is_actually_servable`: uploads a real
file, drains the outbox, then performs a genuine `MockMvc` `GET` against
every URL `MediaAssetView.variantUrls()` returns, original included, and
asserts the bytes round-trip). That last test is deliberately end-to-end
through `LocalMediaServingController` rather than a string comparison of
URLs — a string comparison is exactly what let the original-file 404 bug
described in §5/§6 ship in the first place; only fetching the URL for real
proves it resolves. `MediaAndReferencesIT` and `CatalogEventsIT` prove the
compatibility guarantee — the pre-existing gallery/fallback/event-announcement
behavior is unchanged from the caller's perspective.

**A cross-class test-isolation gap**, also found this session: `media_configuration`
is real, mutable application state shared by every IT class in the same
JVM (see `TestFixtures`'s own comment on why it is deliberately excluded
from per-test truncation), so `MediaAdminControllerIT`'s own reset of it
must run both `@BeforeEach` *and* `@AfterEach` — resetting only beforehand
left whatever that class's last test happened to set (e.g. `s3`) in place
for whichever IT class ran next in the same shared context, silently, at
the mercy of JUnit's class ordering. Running only a subset of media tests
via `--tests` (rather than the full suite) reproduced this reliably as
`SdkClientException: Unable to load credentials` — a downstream class
inheriting `s3` as the active provider and genuinely trying to reach AWS.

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
