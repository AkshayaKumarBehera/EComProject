package com.fashion.commerce.catalog.api;

import java.util.UUID;

public interface ProductListingService {

    /**
     * Products in a category, including its subcategories.
     *
     * <p>Descendants are included by default because that is what a customer
     * means by "Women": a listing that showed only products pinned directly to
     * the parent would be almost empty in any real taxonomy.
     *
     * <p>Facet counts come back with the page because they describe the same
     * result set. Fetching them separately guarantees they will eventually be
     * computed against a different one.
     *
     * @param sort one of {@code newest}, {@code price_asc}, {@code price_desc}, {@code name}
     */
    ProductPage inCategory(String categoryCode, UUID storeId, String locale,
                           ProductFilter filter, String sort, int page, int size);

    /**
     * The same listing, narrowed to one market.
     *
     * <p>Products withdrawn in the market are excluded from the grid, its total
     * and its facet counts alike — all three share one definition of sellable,
     * so a withdrawal cannot show up in the count but not the rows. Prices come
     * from that market too, so a listing's "from" figure matches what the
     * product page will quote.
     *
     * <p>A null market behaves exactly as {@link #inCategory} does.
     */
    ProductPage inCategoryForMarket(String categoryCode, UUID storeId, UUID marketId, String locale,
                                    ProductFilter filter, String sort, int page, int size);

    /**
     * Market listing in the currency the commerce context resolved. Currency is
     * an input to price resolution, never a symbol applied after the query.
     */
    ProductPage inCategoryForMarket(String categoryCode, UUID storeId, UUID marketId,
                                    String currency, String locale, ProductFilter filter,
                                    String sort, int page, int size);

    /**
     * Tiles for an explicit set of product codes, priced for this market.
     *
     * <p>For rails whose membership a browser remembers rather than the
     * catalogue deciding — "recently viewed" being the one that exists. The
     * price is resolved now, not replayed: a tile captured in the USA and shown
     * in India has to read the Indian price, and a client that stored $33.99
     * alongside the product cannot know that.
     *
     * <p>Returns only codes sellable here, in the order given, so recency
     * survives and a product withdrawn in this market leaves the rail exactly as
     * it leaves a listing. Facets are empty; a rail has nothing to filter.
     */
    ProductPage byCodes(java.util.List<String> codes, UUID storeId, UUID marketId,
                        String currency, String locale);
}
