# FX Price Generation

`ExchangeRateProvider` isolates pricing from a particular provider. The current
`DatabaseExchangeRateProvider` resolves an effective, active `fx_rate`.

```text
source PriceEntry
 -> effective FX rate
 -> BigDecimal raw conversion
 -> currency display precision
 -> PriceRoundingService
 -> preview
 -> explicit generate action
 -> FX_DERIVED PriceEntry with lineage
```

Backoffice supports rate creation/activation, rounding-rule management and a
preview-before-generate flow. `NORMAL_DECIMAL`, `WHOLE_NUMBER`, `END_99`,
`END_95` and `CUSTOM` strategies are centralized.

Generation does not overwrite a `MANUAL` entry. Editing an FX-derived entry
marks it as a merchant override and protects it from later regeneration.
Orders retain accepted amounts and are never recalculated when FX changes.

