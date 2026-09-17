# Platform channels and future capabilities

## Implemented channels

- `storefront/`: Angular customer web channel.
- `backoffice/`: Angular administrator and merchandising channel.

## Skeleton channels

- `mobile/`: React Native / Expo customer mobile shell.
- `pos/`: reserved Angular point-of-sale shell.
- `store-app/`: reserved Angular store-associate shell.

Each channel must call backend APIs. None may reimplement pricing, inventory,
promotion, payment, or order workflows locally.

## Future backend bounded contexts

| Module | Responsibility | Intentionally not implemented yet |
|---|---|---|
| `crmloyalty` | Customer engagement profiles and loyalty account boundary | customer segmentation persistence, tier policy, points ledger, earn/burn rules |
| `analytics` | Read-only metric query boundary | warehouse, event pipeline, BI connector, metrics definitions |
| `recommendation` | AI/recommendation boundary | training data, model/provider, ranking, experimentation, inference |
| `marketplace` | Seller, offer, and settlement boundary | offer selection, commissions, returns, tax invoices, payout execution |
| `retail` | POS terminal and store-associate operation boundary | offline journal, terminal payments, reconciliation, pickup/return workflows |

The modules export contracts only. They contain no controllers, persistence, or
business-policy implementation, so introducing any of them later remains a
deliberate bounded-context design decision.
