# Multi-country Pricing

Each market/currency price is commercial data. A manually published USA price
of USD 59 is independent from an India price of INR 3,499 and wins over any FX
suggestion.

Price Lists may be scoped to Store, WebsiteMarket or Market and always name a
currency. Since V60 they carry no customer dimension at all — a Price List is a
shared price, and who is buying is a Price Rule or a Price Override. See
[B2B_PRICING.md](B2B_PRICING.md). Resolution requires the request currency to match. A currency switch
therefore performs a new lookup; it never relabels an amount with another
currency symbol.

FX is currently available through the explicit generation workflow. Runtime FX
fallback is not implemented; the context/list flags reserve that capability.
Generated entries preserve their
source entry, rate id, rate used, raw calculated price and source type.

Search projections are partitioned by Store, WebsiteMarket, Market and currency.
Cart market switching reruns assortment, price, tax, delivery and promotion
calculation under the newly resolved context.
