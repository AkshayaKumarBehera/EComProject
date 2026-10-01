# Storefront navigation

How the main menu in the storefront header is decided, and what it takes to
change it.

## Two sources, in order

The header asks for a published menu first, and derives one from the catalogue
when there isn't one.

```
GET /storefront/v1/menus/at/HEADER
  200 -> render that menu
  404 -> GET /storefront/v1/navigation   (the category tree)
          failure -> the static fallback compiled into NavigationStore
```

Preference rather than replacement. Publishing a product is already the act that
puts its department in the menu, and requiring every site to build a menu by hand
before its header worked would lose that. The CMS menu is for what the catalogue
cannot express — an editorial link, a campaign, a heading over a column.

Both paths collapse into `NavItem` (`storefront/src/app/core/navigation.models.ts`)
so `MegaMenuComponent` renders either without knowing which it got.

### The static fallback

`NavigationStore.FALLBACK` lists departments only. It is what server-side
rendering emits before any API call has happened, so it has to agree with
`category.position` — if the two disagree the menu visibly rearranges itself on
hydration. Departments change about once a year; anything deeper would go stale
without anyone noticing.

## By slot, not by name

`/storefront/v1/menus/at/{location}` looks a menu up by its `location`
(`HEADER`, `FOOTER`, `MEGA`, `SIDEBAR`), not by its code. The storefront's
question is "what goes in the header here", and a menu's code is a label someone
can rename in the Backoffice without meaning to empty the navigation.

Scope precedence is the same as a page's — market, then website, then the store's
global menu. Nothing in the schema stops two menus claiming one slot in the same
scope, so the tie is broken by code rather than left to row order
(`DefaultMenuDirectory.find`).

`/storefront/v1/menus/{code}` still exists for a client that wants a named menu.

## Link types the header renders

| Type | Renders as |
|---|---|
| `CATEGORY` | a link, built through `StoreContextService.path('c', code)` so it keeps the country/storefront scope |
| `URL` | the URL exactly as written; `noopener noreferrer` when it opens a new tab |
| `NONE` | a heading — a `<button>` at the top level so the keyboard can open its panel, plain text lower down |
| `PAGE` | **plain text.** See below. |

### PAGE items do not link

The storefront has no route that renders a CMS page — `/p/:code` is a product.
A `PAGE` link would fall into the storefront's catch-all route and quietly land
the shopper on the home page, so it renders as text instead.

This is surfaced in the Backoffice menu editor rather than swallowed at render
time: a `HEADER` menu carrying a `PAGE` item shows a warning naming the items and
what to do about them. Making these link is a matter of adding a page route to
the storefront and pointing it at `/storefront/v1/content/pages/{slug}`, which
already exists and is unused.

### An empty menu falls through

A published menu whose items all render to nothing falls back to the catalogue. A
header with no navigation in it is a broken site, not a configuration choice.

## Changing the menu

Almost everything is Backoffice work. None of it needs SQL or a deploy.

| Change | Where |
|---|---|
| Add, rename, archive, or re-parent a department | Catalog → Categories |
| Reorder departments | Catalog → Categories → **Menu order** |
| Show or hide a department in one store | Base Store → store → Navigation |
| Put a non-category item in the header | Content → Menus (publish a `HEADER` menu) |

### Reordering

`PUT /admin/v1/catalog/categories/order` takes a whole ordering, not one
position — sending positions one at a time is how orderings end up with two
categories claiming the same slot. The server rejects a list that is not a
permutation of the active root categories, naming what was left out.

The screen (`backoffice/src/app/categories/department-order.page.ts`) shows
exactly that set, in the server's own order, and saves nothing until asked:
reordering is a sequence of small moves, and saving each one would write
half-finished orderings to a live menu.

Sub-categories are ordered within their parent by
`PUT /admin/v1/catalog/categories/{parentCode}/children/order`. That endpoint is
audited and covered by `DepartmentOrderIT`, but has no Backoffice screen yet.

### Deriving vs. overriding

A category is in a store's menu unless something in it sells elsewhere and
nothing in it sells there. `category_store` (V64) settles one category for one
store either way; everything without a row keeps deriving. See the migration's
own comment for why this is an override rather than an inclusion list.

## Tests

- `MenuDirectoryIT` — slot lookup, scope precedence, contested slots, draft menus
- `DepartmentOrderIT` — the ordering endpoint's own rules
- `navigation.store.spec.ts` — which source wins, and every fallback
- `mega-menu.spec.ts` — link types, new-tab safety, headings
- `department-order.page.spec.ts` — the set offered and the payload sent
