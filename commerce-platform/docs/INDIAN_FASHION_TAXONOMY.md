# Indian fashion taxonomy and assisted classification

The catalogue keeps structural hierarchy separate from descriptive facets:

- Categories provide navigation: `Women → Clothing → Kurtas → Long Kurtas`.
- Variant axes provide purchasable SKU choices: colour and size.
- Attributes provide independent, searchable product facets.

The apparel vocabulary includes these Indian-fashion attributes:

| Attribute | Values include |
| --- | --- |
| Craft | Kantha, Block Print, Ikat, Kalamkari, Chikankari, Ajrakh, Handloom |
| Fabric | Cotton, Silk, Linen, Khadi, Rayon, Chanderi |
| Occasion | Casual, Office, Festive, Wedding, Party, Traditional |

Craft and occasion are multi-valued; fabric is currently single-valued. All
three are category-scoped facets inherited by apparel subcategories, so they
are available for filtering without duplicating category trees.

## Assisted classification

`ProductClassificationService` is a provider-neutral, human-in-the-loop API.
A future model can consume product images and description and return candidates
such as `women-kurtas`, `cotton`, `block-print`, `casual`, `indigo`, and
`floral`, with confidence and evidence. Suggestions start as `PENDING_REVIEW`.
Only explicit merchandiser approval may write category or attribute values to
the catalogue; automatic publishing is intentionally not part of this contract.
