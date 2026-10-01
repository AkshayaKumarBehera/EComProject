/**
 * View models for the storefront.
 *
 * <p>Deliberately not the backend's DTOs. A tile needs a name, an image and a
 * price; `ProductSummary` from the catalog API carries none of the three. That
 * gap is real and is recorded in the home page's data service — modelling the
 * view honestly here keeps the gap visible instead of letting the UI quietly
 * shrink to whatever the API happens to return.
 */
