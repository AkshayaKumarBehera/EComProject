package com.fashion.commerce.occ.web;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.inventory.api.StockLocation;
import com.fashion.commerce.occ.OccProductMapper;
import com.fashion.commerce.pricing.api.PriceQuery;
import com.fashion.commerce.pricing.api.PriceRange;
import com.fashion.commerce.pricing.api.PriceRangeService;
import com.fashion.commerce.review.api.*;
import com.fashion.commerce.search.api.ProductSearchService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/**
 * The rest of the OCC product surface: suggestions, detail, references, reviews
 * and stock.
 *
 * <p>Adapters throughout — every one of these translates an existing service's
 * result into OOTB's wire shape and adds no behaviour of its own. Where this
 * platform holds nothing for an OOTB field it is emitted as null rather than
 * omitted, because a client reading {@code product.configurable} expects a value
 * and not an absent key.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/products")
class OccProductController {

    private final ProductQueryService products;
    private final ProductSearchService search;
    private final ProductReferenceService references;
    private final ReviewService reviews;
    private final MediaService media;
    private final MediaUrls mediaUrls;
    private final PriceRangeService prices;
    private final InventoryService inventory;
    private final StoreDirectory stores;

    OccProductController(ProductQueryService products, ProductSearchService search,
                         ProductReferenceService references, ReviewService reviews,
                         MediaService media, MediaUrls mediaUrls, PriceRangeService prices,
                         InventoryService inventory, StoreDirectory stores) {
        this.products = products;
        this.search = search;
        this.references = references;
        this.reviews = reviews;
        this.media = media;
        this.mediaUrls = mediaUrls;
        this.prices = prices;
        this.inventory = inventory;
        this.stores = stores;
    }

    // ------------------------------------------------------------ suggestions

    @GetMapping("/suggestions")
    OccDtos.SuggestionList suggestions(@PathVariable String baseSiteId,
                                       @RequestParam @NotBlank String term,
                                       @RequestParam(defaultValue = "10") int max,
                                       @RequestParam(defaultValue = "DEFAULT") String fields) {
        UUID storeId = requireStore(baseSiteId);
        return new OccDtos.SuggestionList(search.suggest(storeId, term, max).stream()
            .map(s -> new OccDtos.Suggestion(s.value()))
            .toList());
    }

    // --------------------------------------------------------- product detail

    @GetMapping("/{productCode}")
    OccDtos.Product product(@PathVariable String baseSiteId,
                            @PathVariable String productCode,
                            @RequestParam(defaultValue = "DEFAULT") String fields,
                            @RequestParam(required = false) String processType,
                            @RequestParam(required = false) String region,
                            @RequestParam(required = false) String userId) {
        UUID storeId = requireStore(baseSiteId);

        // Store-scoped: a product that exists but is not published here returns
        // empty, deliberately indistinguishable from one that does not exist, so
        // an unreleased style cannot be confirmed by probing.
        ProductSummary summary = products.findByCodeInStore(productCode, storeId)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));

        // processType, region and userId select price lists in OOTB. This
        // platform resolves price from store, segment and validity window, and
        // has no equivalent of the first two — so they are accepted and have no
        // effect rather than being rejected, which would break a client that
        // sends them out of habit. userId is likewise not honoured: taking a
        // customer id from a query parameter would let any caller ask what
        // somebody else is charged.
        return detail(summary, storeId, fields);
    }

    // ------------------------------------------------------------- references

    @GetMapping("/{productCode}/references")
    OccDtos.ProductReferenceList references(@PathVariable String baseSiteId,
                                            @PathVariable String productCode,
                                            @RequestParam(required = false) String referenceType,
                                            @RequestParam(defaultValue = "2147483647") int pageSize,
                                            @RequestParam(defaultValue = "DEFAULT") String fields) {
        UUID storeId = requireStore(baseSiteId);
        products.findByCodeInStore(productCode, storeId)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));

        // Unspecified means every type, which is what the contract says — and is
        // why the internal list lives here rather than being inferred from
        // whatever happens to be linked.
        List<String> wanted = referenceType == null || referenceType.isBlank()
            ? List.of("CROSS_SELL", "UP_SELL", "SIMILAR", "COMPLETE_THE_LOOK", "ACCESSORY")
            : Arrays.stream(referenceType.split(",")).map(String::trim)
                .filter(t -> !t.isEmpty()).map(OccProductMapper::referenceTypeIn).toList();

        List<OccDtos.ProductReference> found = new ArrayList<>();
        for (String type : wanted) {
            for (ProductSummary target : references.referencesOf(productCode, type)) {
                if (found.size() >= Math.max(pageSize, 0)) break;
                // Referenced products are summarised, not fully resolved: a
                // "you may also like" strip needs a name, a price and a picture,
                // and resolving variants and galleries for each would turn one
                // request into a dozen.
                found.add(new OccDtos.ProductReference(OccProductMapper.referenceTypeOut(type),
                    null, null, Boolean.FALSE, brief(target, storeId)));
            }
        }
        return new OccDtos.ProductReferenceList(found);
    }

    // ---------------------------------------------------------------- reviews

    @GetMapping("/{productCode}/reviews")
    OccDtos.ReviewList reviews(@PathVariable String baseSiteId,
                               @PathVariable String productCode,
                               @RequestParam(required = false) Integer maxCount,
                               @RequestParam(defaultValue = "DEFAULT") String fields) {
        requireStore(baseSiteId);
        List<ReviewView> published = reviews.publishedFor(productCode);
        if (maxCount != null && maxCount >= 0 && maxCount < published.size()) {
            published = published.subList(0, maxCount);
        }
        return new OccDtos.ReviewList(published.stream().map(this::review).toList());
    }

    /**
     * {@code @DecimalMin}/{@code @DecimalMax} rather than {@code @Min}/{@code @Max}:
     * the latter are undefined for {@code double} because of rounding, and
     * silently did not fire — a rating of 9 reached the service and came back as
     * a 422 from business logic instead of a 400 from validation.
     */
    record ReviewCreate(@NotNull @DecimalMin("1") @DecimalMax("5") Double rating,
                        String alias,
                        @Size(max = 200) String headline,
                        @Size(max = 4000) String comment) {}

    /**
     * Anonymous review submission, as the contract specifies.
     *
     * <p>This is the one place the OCC surface and the storefront genuinely
     * disagree. The storefront accepts a review only from a customer who took
     * delivery — which removes review spam outright — while this endpoint is
     * defined as anonymous, and enforcing the stricter rule here would make it
     * refuse every request it ever received.
     *
     * <p>Reconciled through moderation rather than by weakening either: an
     * anonymous review is accepted, marked unverified, and enters the same
     * PENDING queue. What an anonymous writer can do is create work for a
     * moderator, not put words on the site.
     */
    @PostMapping("/{productCode}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    OccDtos.Review createReview(@PathVariable String baseSiteId,
                                @PathVariable String productCode,
                                @Valid @RequestBody ReviewCreate request,
                                @RequestParam(defaultValue = "DEFAULT") String fields) {
        UUID storeId = requireStore(baseSiteId);
        products.findByCodeInStore(productCode, storeId)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));

        return review(reviews.writeAnonymous(new ReviewCommand(productCode, null,
            (int) Math.round(request.rating()), request.headline(), request.comment(), null),
            request.alias()));
    }

    // ------------------------------------------------------------------ stock

    @GetMapping("/{productCode}/stock")
    OccDtos.StoreFinderStockSearchPage stock(@PathVariable String baseSiteId,
                                             @PathVariable String productCode,
                                             @RequestParam(required = false) String location,
                                             @RequestParam(required = false) Double latitude,
                                             @RequestParam(required = false) Double longitude,
                                             @RequestParam(defaultValue = "0") int currentPage,
                                             @RequestParam(defaultValue = "20") int pageSize,
                                             @RequestParam(defaultValue = "DEFAULT") String fields) {
        UUID storeId = requireStore(baseSiteId);
        List<StockLocation> all = matching(productCode, storeId, location, latitude, longitude);

        int from = Math.min(Math.max(currentPage, 0) * Math.max(pageSize, 1), all.size());
        int to = Math.min(from + Math.max(pageSize, 1), all.size());

        return new OccDtos.StoreFinderStockSearchPage(
            all.subList(from, to).stream().map(this::pointOfService).toList(),
            new OccDtos.Pagination(currentPage, pageSize,
                (int) Math.ceil((double) all.size() / Math.max(pageSize, 1)),
                (long) all.size(), null),
            List.of(new OccDtos.Sort("distance", "Distance", true)),
            latitude == null ? null : new OccDtos.GeoPoint(latitude, longitude),
            location, null, null);
    }

    /**
     * The count alone, in a header.
     *
     * <p>OOTB clients call this to decide whether to render a "find in store"
     * control at all, and building the whole page to throw the body away is work
     * nobody asked for.
     */
    @RequestMapping(value = "/{productCode}/stock", method = RequestMethod.HEAD)
    ResponseEntity<Void> stockCount(@PathVariable String baseSiteId,
                                    @PathVariable String productCode,
                                    @RequestParam(required = false) String location,
                                    @RequestParam(required = false) Double latitude,
                                    @RequestParam(required = false) Double longitude) {
        UUID storeId = requireStore(baseSiteId);
        // The same filtering as the GET. Counting without it made HEAD and GET
        // disagree for a location search — the client would render a control
        // that opens an empty list.
        int total = matching(productCode, storeId, location, latitude, longitude).size();

        // 204 when there is nowhere to collect it, as the contract allows: the
        // client hides the control rather than opening an empty list.
        return ResponseEntity.status(total == 0 ? HttpStatus.NO_CONTENT : HttpStatus.OK)
            .header("x-total-count", String.valueOf(total))
            .build();
    }

    @GetMapping("/{productCode}/stock/{storeName}")
    OccDtos.Stock stockAt(@PathVariable String baseSiteId,
                          @PathVariable String productCode,
                          @PathVariable String storeName,
                          @RequestParam(defaultValue = "DEFAULT") String fields) {
        UUID storeId = requireStore(baseSiteId);
        UUID variantId = firstVariant(productCode, storeId);

        StockLocation at = inventory.collectionPointFor(variantId, storeName)
            .orElseThrow(() -> BusinessException.notFound("PointOfService", storeName));
        return stockOf(at);
    }

    // ----------------------------------------------------------------- detail

    private OccDtos.Product detail(ProductSummary summary, UUID storeId, String fields) {
        boolean basic = "BASIC".equalsIgnoreCase(fields);
        boolean full = "FULL".equalsIgnoreCase(fields);

        List<UUID> variants = products.sellableVariantIds(summary.code());
        PriceRange range = prices.rangeFor(new PriceQuery(null, summary.id(), null, Set.of(),
            storeId, "INR", 1, Instant.now()), variants).orElse(null);

        int available = variants.stream()
            .mapToInt(v -> inventory.availableInStore(v, storeId)).sum();

        ProductCopy copy = products.copyFor(summary.code(), null).orElse(null);
        RatingSummary rating = reviews.summaryFor(summary.code());

        List<OccDtos.Image> images = basic ? List.of()
            : media.galleryFor(summary.code(), null, full ? "zoom" : "product").stream()
                .map(m -> new OccDtos.Image(m.usage(), m.format(), m.url(),
                    copy == null ? summary.name() : copy.name(), 0))
                .toList();

        OccDtos.Price price = range == null ? null : new OccDtos.Price("INR", range.from(),
            range.varies() ? "FROM" : "BUY",
            OccProductMapper.formatted(range.from()), 1L, null);

        OccDtos.PriceRange priceRange = range == null || !range.varies() ? null
            : new OccDtos.PriceRange(
                new OccDtos.Price("INR", range.from(), "BUY",
                    OccProductMapper.formatted(range.from()), 1L, null),
                new OccDtos.Price("INR", range.to(), "BUY",
                    OccProductMapper.formatted(range.to()), 1L, null));

        return new OccDtos.Product(summary.code(),
            copy == null ? summary.name() : copy.name(),
            "/p/" + summary.code(),
            basic || copy == null ? null : copy.description(),
            basic || copy == null ? null : copy.summary(),
            null,
            available > 0, Boolean.FALSE,
            rating.average() == null ? null : rating.average().doubleValue(),
            rating.reviewCount(),
            price, priceRange, images,
            basic ? null : new OccDtos.Stock(StockLocation.statusFor(available),
                (long) available, Boolean.FALSE),
            Boolean.FALSE, Boolean.FALSE, null, Boolean.FALSE);
    }

    /** A referenced product: enough for a strip, without resolving its whole page. */
    private OccDtos.Product brief(ProductSummary target, UUID storeId) {
        PriceRange range = prices.rangeFor(new PriceQuery(null, target.id(), null, Set.of(),
            storeId, "INR", 1, Instant.now()),
            products.sellableVariantIds(target.code())).orElse(null);

        return new OccDtos.Product(target.code(), target.name(), "/p/" + target.code(),
            null, null, null, null, null, null, null,
            range == null ? null : new OccDtos.Price("INR", range.from(),
                range.varies() ? "FROM" : "BUY",
                OccProductMapper.formatted(range.from()), 1L, null),
            null, List.of(), null, null, null, null, null);
    }

    private OccDtos.Review review(ReviewView source) {
        return new OccDtos.Review(source.id().toString(), (double) source.rating(),
            source.authorName(), null, source.title(), source.body(),
            source.createdAt() == null ? null : source.createdAt().toString());
    }

    private OccDtos.PointOfService pointOfService(StockLocation at) {
        return new OccDtos.PointOfService(at.code(), at.displayName(),
            // The same AddressWsDTO a customer address uses, as OOTB does —
            // a store card simply leaves the personal fields empty.
            new OccDtos.Address(null, null, null, null, null, null,
                at.line1(), at.line2(), at.city(), null, null, at.postalCode(),
                at.phone(), null, null, new OccDtos.Country(at.country(), at.country()),
                null, null, null, null),
            at.latitude() == null ? null : new OccDtos.GeoPoint(at.latitude(), at.longitude()),
            at.distanceKm(), OccProductMapper.formattedDistance(at.distanceKm()),
            stockOf(at));
    }

    private OccDtos.Stock stockOf(StockLocation at) {
        return new OccDtos.Stock(at.status(), (long) at.available(), Boolean.FALSE);
    }

    /**
     * Collection points matching whatever the caller narrowed by.
     *
     * <p>A free-text location with no geocoder behind it is matched against the
     * town, state and postcode already held. Pretending to geocode would be
     * worse than matching plainly: a wrong coordinate silently reorders every
     * result and nothing looks broken.
     */
    private List<StockLocation> matching(String productCode, UUID storeId, String location,
                                         Double latitude, Double longitude) {
        List<StockLocation> all = inventory.collectionPointsFor(
            firstVariant(productCode, storeId), storeId, latitude, longitude);

        if (location == null || location.isBlank() || latitude != null) return all;

        String needle = location.trim().toLowerCase(Locale.ROOT);
        return all.stream().filter(at ->
                contains(at.city(), needle) || contains(at.postalCode(), needle)
             || contains(at.state(), needle) || contains(at.displayName(), needle))
            .toList();
    }

    /**
     * Stock is per SKU, but OOTB asks by product code.
     *
     * <p>The first sellable variant stands for the style, which is what a
     * "is it in this shop" question means before a size has been chosen. A
     * client that needs a specific size asks with that variant's own code.
     */
    private UUID firstVariant(String productCode, UUID storeId) {
        products.findByCodeInStore(productCode, storeId)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));
        return products.sellableVariantIds(productCode).stream().findFirst()
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private UUID requireStore(String baseSiteId) {
        return stores.idForCode(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));
    }
}
