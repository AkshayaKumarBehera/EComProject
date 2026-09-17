# Scalability foundation

## Already implemented

- Stores have country, locale, currency, tax, checkout, delivery and payment
  configuration.
- Stores can be assigned multiple warehouses with sourcing priority.
- Product publication, prices, stock, and delivery are store-aware.
- Markets, legal entities, delivery/billing countries, currency, country, and
  region-aware tax/fulfilment records are already modeled.

This supports one to hundreds of stores without changing the core domain model.

## Marketplace foundation

The `marketplace` module and `V28__marketplace_foundation.sql` introduce only
the seller, seller-to-store, seller offer, and settlement-header boundaries.
They are deliberately inactive: existing checkout continues to use current
product pricing and inventory. Before activation, define offer selection,
seller inventory ownership, commission, cancellations/returns, tax invoices,
settlement lines, and payouts.

## Retail channels

The `retail` module holds API contracts for POS terminals and store-associate
pickup tasks. The POS and Store App front-end skeletons remain separate
channels. Future work must implement offline transaction journaling, terminal
payments, reconciliation, and role-scoped APIs rather than copying commerce
rules into a client.

## International expansion

Use the existing market/store/country/currency/locale and delivery/billing
country structures. Add country-specific payment methods, carrier contracts,
tax registrations, catalog compliance, and exchange-rate policy per market;
do not fork the application by country.
