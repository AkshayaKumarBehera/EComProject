package com.fashion.commerce.occ.web;

import java.math.BigDecimal;
import java.util.List;

/**
 * The OCC {@code ProductSearchPage} wire shape.
 *
 * <p>Field names and nesting are taken from the platform's own
 * {@code ProductSearchPageWsDTO} and its collaborators rather than from what
 * this platform happens to hold, because the whole value of the endpoint is that
 * an existing storefront talks to it unchanged. The nesting is odd by modern
 * taste — {@code query.query.value}, a {@code stock} object where a boolean
 * would do — and is reproduced exactly, since a client expecting it will not
 * find a tidier field and will fail silently rather than loudly.
 *
 * <p>Where a field exists in OOTB but this platform has nothing to put in it,
 * it is emitted as null rather than omitted: a client that reads
 * {@code product.configurable} should get {@code false}, not an absent key.
 */
final class OccDtos {

    record Query(String value) {}

    /** {@code SearchStateWsDTO} — the wrapper OCC puts around every query string. */
    record SearchState(Query query, String url) {}

    /** {@code PriceWsDTO}. {@code priceType} is BUY or FROM. */
    record Price(String currencyIso, BigDecimal value, String priceType,
                 String formattedValue, Long minQuantity, Long maxQuantity) {}

    /** {@code PriceRangeWsDTO} — what a style with SKUs at several prices shows. */
    record PriceRange(Price minPrice, Price maxPrice) {}

    /**
     * {@code StockWsDTO}. An object rather than a boolean, and
     * {@code stockLevelStatus} carries OOTB's own vocabulary — {@code inStock},
     * {@code lowStock}, {@code outOfStock} — which clients branch on directly.
     */
    record Stock(String stockLevelStatus, Long stockLevel, Boolean isValueRounded) {}

    /** {@code ImageWsDTO}. {@code imageType} is PRIMARY or GALLERY. */
    record Image(String imageType, String format, String url, String altText,
                 Integer galleryIndex) {}

    /** {@code ProductWsDTO}, trimmed to what a search result actually carries. */
    record Product(String code, String name, String url, String description, String summary,
                   String manufacturer, Boolean purchasable, Boolean availableForPickup,
                   Double averageRating, Integer numberOfReviews,
                   Price price, PriceRange priceRange, List<Image> images, Stock stock,
                   Boolean multidimensional, Boolean configurable, String configuratorType,
                   Boolean volumePricesFlag) {}

    /** {@code FacetValueWsDTO}. OOTB carries no code — the query string is the handle. */
    record FacetValue(String name, Long count, SearchState query, Boolean selected) {}

    /**
     * {@code FacetWsDTO}.
     *
     * <p>{@code topValues} is a genuine list rather than a count: OOTB clients
     * render it above a "show more" control, so returning a number instead would
     * leave that section empty.
     */
    record Facet(String name, Integer priority, Boolean category, Boolean multiSelect,
                 Boolean visible, List<FacetValue> topValues, List<FacetValue> values) {}

    /** {@code SortWsDTO} as commercewebservices declares it. */
    record Sort(String code, String name, Boolean selected) {}

    /** {@code PaginationWsDTO} for search. */
    record Pagination(Integer currentPage, Integer pageSize, Integer totalPages,
                      Long totalResults, String sort) {}

    /**
     * {@code BreadcrumbWsDTO}.
     *
     * <p>{@code truncateQuery} drops this selection and everything applied after
     * it, which is what a client uses when the chips are rendered as a path
     * rather than as independent tags.
     */
    record Breadcrumb(String facetCode, String facetName,
                      String facetValueCode, String facetValueName,
                      SearchState removeQuery, SearchState truncateQuery) {}

    record SpellingSuggestion(String suggestion, String query) {}

    /** {@code ProductSearchPageWsDTO}. */
    record ProductSearchPage(String freeTextSearch, String categoryCode,
                             String keywordRedirectUrl,
                             SpellingSuggestion spellingSuggestion,
                             List<Product> products, List<Sort> sorts,
                             Pagination pagination, SearchState currentQuery,
                             List<Breadcrumb> breadcrumbs, List<Facet> facets) {}

    // ------------------------------------------------------------ suggestions

    /** {@code SuggestionWsDTO} — OOTB carries only the term itself. */
    record Suggestion(String value) {}

    record SuggestionList(List<Suggestion> suggestions) {}

    // ------------------------------------------------------------- references

    /**
     * {@code ProductReferenceWsDTO}.
     *
     * <p>{@code target} is the referenced product; {@code preselected} is an
     * OOTB field for configurable products, which this catalogue has none of.
     */
    record ProductReference(String referenceType, String description,
                            Integer quantity, Boolean preselected, Product target) {}

    record ProductReferenceList(List<ProductReference> references) {}

    // ---------------------------------------------------------------- reviews

    /**
     * {@code ReviewWsDTO}.
     *
     * <p>{@code alias} is the display name a writer chose. It is the only
     * identity an anonymous review has, and never an email or a phone number.
     */
    record Review(String id, Double rating, String alias, String principal,
                  String headline, String comment, String date) {}

    record ReviewList(List<Review> reviews) {}

    // ----------------------------------------------------------- stock levels

    /** {@code GeoPointWsDTO}. */
    record GeoPoint(Double latitude, Double longitude) {}

    record Country(String isocode, String name) {}

    /**
     * {@code PointOfServiceWsDTO}.
     *
     * <p>{@code formattedDistance} is carried as well as the number because OOTB
     * clients print it directly, and unit choice is a presentation decision the
     * server should not leave to five different callers.
     */
    record PointOfService(String name, String displayName, Address address,
                          GeoPoint geoPoint, Double distanceKm,
                          String formattedDistance, Stock stockInfo) {}

    record StoreFinderStockSearchPage(List<PointOfService> stores, Pagination pagination,
                                      List<Sort> sorts, GeoPoint sourceLatitudeLongitude,
                                      String locationText, Integer boundNorthLatitude,
                                      Integer boundSouthLatitude) {}

    // ------------------------------------------------- base sites and stores

    /** {@code LanguageWsDTO}. */
    record Language(String isocode, String name, String nativeName, Boolean active) {}

    /** {@code CurrencyWsDTO}. */
    record Currency(String isocode, String name, String symbol, Boolean active) {}

    /**
     * {@code DeliveryModeWsDTO}. Shared by the base store and the cart.
     *
     * <p>{@code deliveryCost} means different things in the two places, and
     * deliberately so: on a base store it is the mode's entry rung ("from ₹99"),
     * on a cart it is what this cart is actually charged once the threshold
     * ladder has been applied.
     */
    record DeliveryMode(String code, String name, String description, Price deliveryCost) {}

    record DeliveryModeList(List<DeliveryMode> deliveryModes) {}

    /**
     * {@code BaseStoreWsDTO} — the commercial configuration of a site.
     *
     * <p>Fields this platform has no equivalent for are emitted as null rather
     * than omitted: a client reading {@code externalTaxEnabled} expects a value,
     * and GST is computed here rather than by an external engine, so the honest
     * answer is false and not silence.
     */
    record BaseStore(String name, Boolean externalTaxEnabled, String paymentProvider,
                     String createReturnProcessCode, Double maxRadiusForPosSearch,
                     String submitOrderProcessCode,
                     List<Currency> currencies, Currency defaultCurrency,
                     PointOfService defaultDeliveryOrigin, Language defaultLanguage,
                     List<Country> deliveryCountries, DeliveryModeList deliveryModes,
                     List<Language> languages, List<PointOfService> pointsOfService,
                     Boolean expressCheckoutEnabled) {}

    /** {@code BaseSiteWsDTO}. */
    record BaseSite(String uid, String name, List<BaseStore> stores, String theme,
                    Language defaultLanguage, String locale, String channel,
                    List<String> urlEncodingAttributes, List<String> urlPatterns,
                    Boolean isolated, Boolean registrationEnabled,
                    Boolean requiresAuthentication, java.util.Map<String, String> settings) {}

    record BaseSiteList(List<BaseSite> baseSites) {}

    // -------------------------------------------------------------- addresses

    /** {@code RegionWsDTO}. */
    record Region(String isocode, String isocodeShort, String countryIso, String name) {}

    /**
     * {@code AddressWsDTO}.
     *
     * <p>{@code firstName}/{@code lastName} are split from, and rejoined into,
     * the single recipient name this platform stores. Indian names do not divide
     * reliably into two parts, so the split is on the first space only and the
     * remainder stays together — a round trip through a client preserves what
     * was entered.
     */
    record Address(String id, String title, String titleCode,
                   String firstName, String lastName, String companyName,
                   String line1, String line2, String town, Region region,
                   String district, String postalCode, String phone, String cellphone,
                   String email, Country country, Boolean shippingAddress,
                   Boolean defaultAddress, Boolean visibleInAddressBook,
                   String formattedAddress) {}

    record AddressList(List<Address> addresses) {}

    /** {@code ErrorWsDTO}. */
    record Error(String type, String reason, String message, String subjectType,
                 String subject, String errorCode) {}

    record ErrorList(List<Error> errors) {}

    /**
     * {@code AddressValidationWsDTO}.
     *
     * <p>{@code decision} is OOTB's own vocabulary: ACCEPT when the address is
     * usable as given, REJECT when it cannot be delivered to.
     */
    record AddressValidation(ErrorList errors, String decision,
                             List<Address> suggestedAddresses) {}

    private OccDtos() {}

    // ------------------------------------------------------------------ carts

    /**
     * {@code OrderEntryWsDTO}.
     *
     * <p>{@code entryNumber} is the line's position in the cart, counted from
     * zero, and is <em>not</em> a stable identifier: removing a line renumbers
     * the ones after it, exactly as OOTB does. A client holding an entryNumber
     * across a mutation is holding a stale reference.
     */
    record OrderEntry(Integer entryNumber, Long quantity,
                      Price basePrice, Price totalPrice,
                      Product product, Boolean updateable) {}

    record OrderEntryList(List<OrderEntry> orderEntries) {}

    /**
     * {@code CartModificationWsDTO} — the answer to "what did you actually do
     * with what I asked for".
     *
     * <p>{@code quantityAdded} can be less than the quantity requested, and
     * {@code statusCode} says why. A client that reads only the HTTP status sees
     * a 200 and assumes it got what it asked for, which is why the difference is
     * reported in the body rather than as an error.
     */
    record CartModification(String statusCode, Long quantity, Long quantityAdded,
                            OrderEntry entry, String statusMessage,
                            Boolean deliveryModeChanged) {}

    record CartModificationList(List<CartModification> cartModifications) {}

    /**
     * {@code CartWsDTO}.
     *
     * <p>{@code code} and {@code guid} are deliberately different things: the
     * code identifies the cart to its owner, while the guid is the credential an
     * anonymous holder presents. The guid is populated only on the response that
     * creates a guest cart — see {@code CartView#guestToken}.
     */
    record Cart(String code, String guid, String type, Integer totalItems,
                Price subTotal, Price totalPrice, Price totalPriceWithTax,
                Price totalTax, Price deliveryCost, Price totalDiscounts,
                DeliveryMode deliveryMode, Address deliveryAddress,
                List<OrderEntry> entries, Boolean net, Boolean calculated,
                String user, String paymentType,
                String name, String description, String saveTime) {}

    record CartList(List<Cart> carts) {}

    /**
     * {@code SaveCartResultWsDTO} — a wrapper carrying the cart that was saved,
     * cloned, restored or flagged. OOTB clients read {@code savedCartData}.
     */
    record SaveCartResult(Cart savedCartData) {}

    // ------------------------------------------------- countries and catalogs

    record CountryList(List<Country> countries) {}

    record RegionList(List<Region> regions) {}

    /**
     * {@code CategoryHierarchyWsDTO} — a category and everything under it.
     *
     * <p>{@code url} is the storefront path a client links to; {@code lastModified}
     * is absent because categories here carry no version stamp of their own.
     */
    record CategoryHierarchy(String id, String name, String url,
                             List<CategoryHierarchy> subcategories) {}

    /**
     * {@code CatalogVersionWsDTO}.
     *
     * <p>This platform has no catalog versioning: a product is either published
     * to a store or it is not. The single synthetic version below says so
     * plainly rather than implying a staged/online pair that does not exist.
     */
    record CatalogVersion(String id, String name, List<CategoryHierarchy> categories) {}

    record Catalog(String id, String name, List<CatalogVersion> catalogVersions) {}

    record CatalogList(List<Catalog> catalogs) {}

    // ------------------------------------------------------------------ users

    /**
     * {@code UserWsDTO}.
     *
     * <p>{@code uid} and {@code displayUid} are both the login address in OOTB.
     * {@code customerId} is the stable internal id — the one thing here that does
     * not change when the customer changes their email.
     */
    record User(String uid, String displayUid, String name,
                String firstName, String lastName,
                String title, String titleCode,
                Currency currency, Language language,
                Address defaultAddress, String customerId) {}

    /** {@code UserSignUpWsDTO}. {@code uid} is the login; OOTB also accepts {@code login}. */
    record UserSignUp(String uid, String login, String password,
                      String firstName, String lastName, String titleCode) {}

    /** {@code UserGroupWsDTO} — a customer segment, in OOTB's vocabulary. */
    record UserGroup(String uid, String name) {}

    record UserGroupList(List<UserGroup> userGroups) {}

    // ------------------------------------------------- promotions and vouchers

    /** {@code PromotionWsDTO}. */
    record Promotion(String code, String title, String description,
                     String promotionType, String firedMessage, String couldFireMessage,
                     Integer priority, String startDate, String endDate, Boolean enabled) {}

    record PromotionList(List<Promotion> promotions) {}

    /**
     * {@code PromotionResultWsDTO}.
     *
     * <p>{@code description} carries the fired message — "You saved ₹200" — which
     * is the only part of a promotion a customer actually reads.
     */
    record PromotionResult(String description, Integer consumedEntries,
                           Promotion promotion) {}

    record PromotionResultList(List<PromotionResult> promotions) {}

    /**
     * {@code VoucherWsDTO}. {@code value} is what the voucher is worth in the
     * abstract; {@code appliedValue} is what it actually took off this cart, and
     * the two differ whenever the basket does not qualify.
     */
    record Voucher(String code, String voucherCode, String name, String description,
                   Price value, String valueString, Boolean freeShipping,
                   Price appliedValue) {}

    record VoucherList(List<Voucher> vouchers) {}
}
