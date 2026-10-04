#!/usr/bin/env bash
# Loads every seed, in dependency order, into the database named by $1.
#
#   ./run-seed.sh commerce            # the local dev database
#   ./run-seed.sh seedcheck psql-args # anything else
#
# The order below is the contract. Folders group files by what they configure;
# the numeric prefix is the order they must run in, which is why a file's number
# sometimes sits outside its folder's usual range — 65-sizes.sql is catalog work
# that has to wait for the photographs it copies.
#
# THIS IS FOR A FRESHLY MIGRATED, UNSEEDED DATABASE.
#
# The set is not re-runnable. Several statements insert into tables with no
# unique constraint covering what they write — price_row, product_attribute_value,
# product_store, stock_level and tax_rate all simply gain a second copy of every
# row on a second pass, with no error to say so. Rather than let that happen
# quietly, this refuses to start against a database that already holds seed data.
#
# To reload, drop and recreate the database, migrate it, and run this again.
# To apply one file deliberately, run psql on it yourself.
set -euo pipefail
DB="${1:-commerce}"
CONTAINER="${SEED_CONTAINER:-commerce-db}"
HERE="$(cd "$(dirname "$0")" && pwd)"

if [ "${2:-}" != "--force" ]; then
  existing=$(docker exec -i "$CONTAINER" psql -tA -U commerce -d "$DB" \
    -c "SELECT count(*) FROM product" 2>/dev/null || echo 0)
  if [ "${existing:-0}" -gt 0 ]; then
    echo "Refusing to seed $DB: it already holds $existing products." >&2
    echo "Re-running duplicates rows in price_row, product_attribute_value," >&2
    echo "product_store, stock_level and tax_rate. Drop and re-migrate, or" >&2
    echo "pass --force if you understand what it will do." >&2
    exit 1
  fi
fi

FILES=(
  # Platform reference data, shared by every store.
  _shared/reference/10-reference-data.sql
  _shared/promotion/20-rule-definitions.sql
  _shared/customer/30-dev-accounts.sql

  # Kalā Apparel.
  apparel/store/10-store.sql
  apparel/store/11-legal-entity-and-merchant.sql
  apparel/store/12-delivery.sql
  apparel/store/13-cod.sql
  apparel/store/14-warehouse.sql
  apparel/catalog/20-taxonomy.sql
  apparel/catalog/21-attributes.sql
  apparel/catalog/22-brands-and-axes.sql
  apparel/catalog/23-products.sql
  apparel/catalog/24-publishing.sql
  apparel/price/25-base-prices.sql
  apparel/tax/26-gst.sql
  # Stocks every variant that exists at this point with 8, so it has to run
  # while only the first wave exists. Run it after 30-new-products.sql and it
  # claims those rows too, and their own file's quantity of 10 is silently
  # dropped by its ON CONFLICT.
  apparel/stock/27-stock.sql

  # The second wave of products, with their own prices and stock.
  apparel/catalog/30-new-products.sql
  apparel/price/31-new-product-prices.sql
  apparel/stock/32-new-product-stock.sql
  apparel/catalog/33-copy-and-attributes.sql
  apparel/catalog/34-references-and-reviews.sql
  # The media seeds are NOT run. They write `media`, `media_rendition` and
  # `product_media` — the pre-media-module schema, dropped when media_asset /
  # media_variant / media_assignment replaced it. They are kept, and kept here,
  # because the photography they describe is still the real catalogue; they need
  # porting to the new tables before they can load again. Until then:
  #   apparel/media/60-product-media.sql
  #   apparel/media/61-new-product-media.sql
  #   apparel/media/62-new-products-extra-media.sql
  #   apparel/media/63-four-sarees-extra-media.sql
  #   apparel/media/64-fix-saree-crop-aspect-ratios.sql
  #   apparel/catalog/65-sizes.sql   (its last step copies product_media)

  # FX rates and the market price lists derived from every INR price above.
  # Runs after both apparel price files or the second wave gets no FX rows.
  _shared/price/45-multi-currency-prices.sql

  # Kalā Electronics. Depends on the FX rates immediately above.
  electronics/store/10-store.sql
  electronics/store/11-warehouse.sql
  electronics/store/12-website.sql
  electronics/store/13-website-markets.sql
  electronics/store/14-delivery.sql
  electronics/tax/15-tax-class.sql
  electronics/store/16-gst-and-merchant.sql
  electronics/store/17-cod.sql
  electronics/catalog/20-brand-and-categories.sql
  electronics/catalog/21-products.sql
  electronics/catalog/22-publishing.sql
  electronics/price/40-prices.sql
  electronics/stock/50-stock.sql
  electronics/catalog/23-navigation.sql
  electronics/catalog/24-assortment.sql
  electronics/theme/70-theme.sql

  # VAT/GST for the non-India countries. Last, because it rates every tax
  # class, and electronics/tax/15-tax-class.sql creates one of them.
  _shared/tax/80-international-vat.sql
)

for f in "${FILES[@]}"; do
  printf '%-52s' "$f"
  docker exec -i "$CONTAINER" psql -q -v ON_ERROR_STOP=1 -U commerce -d "$DB" < "$HERE/$f" > /dev/null
  printf 'ok\n'
done
echo "Seeded $DB with ${#FILES[@]} files."
