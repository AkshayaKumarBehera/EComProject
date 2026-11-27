# SQL

Organised by store, then by what each file configures.

```
sql/
  run-seed.sh          the load order, executable
  _shared/             not owned by any one store
    schema/            reference DDL, never run against a live database
    reference/         currencies, locales, tax classes, delivery modes, templates
    promotion/         promotion rule definitions
    customer/          development customer accounts
    price/             FX rates and the market price lists derived from them
    tax/               VAT/GST rates for the countries outside India
  apparel/             Kalā Apparel  (store IN-WEB)
    store/  catalog/  price/  stock/  tax/  media/
  electronics/         Kalā Electronics  (store IN-ELEC)
    store/  catalog/  price/  stock/  tax/  theme/
```

## What goes where

| Folder | Holds |
|---|---|
| `store/` | the store row, its locales and currencies, websites and their domains, website markets, warehouses, delivery, payment and the legal entity behind it |
| `catalog/` | categories, brands, products, variants, attributes, publishing and assortment |
| `price/` | price rows and price lists |
| `stock/` | stock levels |
| `tax/` | tax classes and rates |
| `media/` | photography and its renditions |
| `theme/` | which visual identity a store or website wears |

`_shared/` exists because some data belongs to the platform rather than to a
shop. Currencies, locales and tax classes are global tables; duplicating them
under each store would mean two files racing to own the same rows. What *is*
per-store is the assignment — `store_currency`, `store_locale` — and that lives
in each store's `store/` folder, which is what the split is actually about.

## Numbers are the run order, folders are the subject

A file's numeric prefix is the order it must run in; its folder says what it
configures. The two are deliberately independent, because dependencies do not
respect subject boundaries:

- `electronics/tax/15-tax-class.sql` runs before the electronics catalog,
  because its products name that tax class as they are inserted.
- `apparel/stock/27-stock.sql` runs before `apparel/catalog/30-new-products.sql`.
  It stocks every variant that exists at that moment with 8, so running it later
  would claim the second wave's rows too and silently drop their own quantity
  of 10 — which is exactly the bug that showed up when this split was first
  tried the other way round.
- `apparel/catalog/65-sizes.sql` is catalog work that has to wait for the
  photographs it copies.
- `_shared/tax/80-international-vat.sql` runs last. It gives a rate to every
  tax class that exists, and `electronics/tax/15-tax-class.sql` creates one of
  them.

`run-seed.sh` is the authoritative order. Read it before adding a file.

## Loading

```bash
./run-seed.sh <database>      # default: commerce
```

It expects a **freshly migrated, unseeded** database and refuses to start
against one that already has products. That is not caution for its own sake:

**The set is not re-runnable.** `price_row`, `product_attribute_value`,
`product_store`, `stock_level` and `tax_rate` are all written by statements with
no unique constraint covering what they insert, so a second pass silently adds a
second copy of every row. To reload, drop the database, migrate it, and run
again.

Four statements in `_shared/reference/10-reference-data.sql` carry
`ON CONFLICT DO NOTHING` because migrations now seed `locale`, `currency`,
`page_template` and `template_slot` themselves, and a plain `INSERT` collides on
a freshly migrated schema. Nothing else is guarded, so a mistaken re-run fails
early and loudly rather than halfway through.

## Known gaps

These are pre-existing and were surfaced by loading the set into an empty
database. None of them are caused by the folder layout.

**Product pages show the grid image, not the zoom one.** The media seeds load
(`apparel/media/60-` to `64-`, then `apparel/catalog/65-sizes.sql`) and every
apparel product has its photos, but they store renditions named `grid` and
`zoom`, the names the catalog asks for. The media module only builds URLs for
`thumbnail`, `small`, `medium` and `large`, so it falls back to the original
(the 600 px grid image). Aligning the catalog's format names with the media
module's would let product pages use the 1200 px image. The four electronics
products have no photography at all.

**The electronics store is not created by any SQL.** `IN-ELEC` appears in no
migration and no seed; it was created by hand in the Backoffice. Every
electronics file is written to finish an existing store — `UPDATE store … WHERE
code = 'IN-ELEC'` — so on a fresh database they match nothing, report success,
and leave the store, its website and its publishing rows absent while still
creating the products and warehouse. Creating `IN-ELEC` needs to move into
`electronics/store/10-store.sql` (or a migration) before a from-scratch load
produces a working second storefront.

**`IN-WEB` is left `DRAFT`.** Nothing in the seeds activates it.

## Verifying a change

The reorganisation was checked by loading the previous flat `seed/` files and
the current tree into two separate freshly-migrated databases and diffing 895
projected rows — prices, categories, stock, products, publishing, stores, tax,
attributes, options, translations, rule definitions, delivery and category
attributes. They matched exactly. The same approach is the way to check any
future change to these files:

```bash
createdb before after            # migrate both with Flyway first
# load the old set into `before`, the new into `after`, then diff
```
