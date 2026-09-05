package com.fashion.commerce.wishlist.domain;

import com.fashion.commerce.catalog.api.MediaService;
import com.fashion.commerce.catalog.api.MediaView;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.VariantSummary;
import com.fashion.commerce.pricing.api.*;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.wishlist.api.WishlistService;
import com.fashion.commerce.wishlist.api.WishlistView;
import com.fashion.commerce.wishlist.persistence.WishlistEntryRepository;
import com.fashion.commerce.wishlist.persistence.WishlistRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
class DefaultWishlistService implements WishlistService {

    private final WishlistRepository wishlists;
    private final WishlistEntryRepository entries;
    private final ProductQueryService products;
    private final MediaService media;
    private final PriceResolver prices;
    private final CartService carts;

    DefaultWishlistService(WishlistRepository wishlists, WishlistEntryRepository entries,
                           ProductQueryService products, MediaService media,
                           PriceResolver prices, CartService carts) {
        this.wishlists = wishlists;
        this.entries = entries;
        this.products = products;
        this.media = media;
        this.prices = prices;
        this.carts = carts;
    }

    // ------------------------------------------------------------ list cards

    @Override
    @Transactional
    public List<WishlistSummary> listsFor(UUID customerId) {
        // Touches first use the same as everything else here: a brand-new
        // customer sees one card, "My Wishlist", rather than an empty page.
        defaultListFor(customerId);
        return wishlists.findByCustomerIdOrderByCreatedAtAsc(customerId).stream()
            .map(this::summarise)
            .toList();
    }

    @Override
    @Transactional
    public WishlistSummary createList(UUID customerId, String name) {
        Wishlist saved = wishlists.save(new Wishlist(customerId, requireName(name)));
        return summarise(saved);
    }

    @Override
    @Transactional
    public WishlistSummary renameList(UUID customerId, UUID wishlistId, String name) {
        Wishlist list = requireList(customerId, wishlistId);
        list.rename(requireName(name));
        return summarise(list);
    }

    @Override
    @Transactional
    public void deleteList(UUID customerId, UUID wishlistId) {
        Wishlist list = requireList(customerId, wishlistId);

        if (wishlists.countByCustomerId(customerId) <= 1) {
            // A product page's save button always needs somewhere to land.
            throw BusinessException.unprocessable("wishlist.last_list",
                "You need at least one wishlist");
        }

        boolean wasDefault = list.isDefaultList();
        wishlists.delete(list);

        if (wasDefault) {
            wishlists.findFirstByCustomerIdOrderByCreatedAtAsc(customerId)
                .ifPresent(Wishlist::makeDefault);
        }
    }

    // ---------------------------------------------------------------- items

    @Override
    @Transactional
    public WishlistView get(UUID customerId, UUID wishlistId) {
        return view(requireList(customerId, wishlistId));
    }

    @Override
    @Transactional
    public WishlistView getDefault(UUID customerId) {
        return view(defaultListFor(customerId));
    }

    @Override
    @Transactional
    public WishlistView add(UUID customerId, UUID wishlistId, String productCode, UUID variantId) {
        var product = products.findByCode(productCode)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));

        if (variantId != null) {
            VariantSummary variant = products.findVariant(variantId)
                .orElseThrow(() -> BusinessException.notFound("Variant", variantId));
            // A variant from a different product would save something the
            // customer never chose, and only surface at move-to-cart.
            if (!variant.productId().equals(product.id())) {
                throw BusinessException.unprocessable("wishlist.variant_mismatch",
                    "That size does not belong to " + productCode);
            }
        }

        Wishlist list = wishlistId == null ? defaultListFor(customerId) : requireList(customerId, wishlistId);
        list.add(product.id(), variantId);
        // Re-fetched rather than viewed in place: the new entry's id is
        // assigned on insert, and the view needs it flushed first.
        return get(customerId, list.getId());
    }

    @Override
    @Transactional
    public WishlistView remove(UUID customerId, UUID entryId) {
        WishlistEntry entry = requireEntry(customerId, entryId);
        Wishlist list = entry.getWishlist();
        list.remove(entry);
        return view(list);
    }

    @Override
    @Transactional
    public WishlistView moveEntry(UUID customerId, UUID entryId, UUID targetWishlistId) {
        WishlistEntry entry = requireEntry(customerId, entryId);
        Wishlist target = requireList(customerId, targetWishlistId);
        Wishlist source = entry.getWishlist();

        if (source.getId().equals(target.getId())) {
            return view(target);
        }

        UUID productId = entry.getProductId();
        UUID variantId = entry.getVariantId();
        // Through the aggregate, not the repository directly: `source.remove`
        // mutates its own in-memory collection immediately, so the view built
        // a few lines down doesn't need a manual flush to see the change —
        // lazy collection initialization does not auto-flush a pending
        // repository-level delete the way an explicit query would.
        source.remove(entry);
        target.add(productId, variantId);
        return get(customerId, target.getId());
    }

    @Override
    @Transactional
    public WishlistView moveToCart(UUID customerId, UUID entryId, UUID cartId) {
        WishlistEntry entry = requireEntry(customerId, entryId);

        if (entry.getVariantId() == null) {
            // Deliberately an error rather than picking one: guessing a size is
            // the fastest route to a return.
            throw BusinessException.unprocessable("wishlist.size_required",
                "Choose a size before moving this to the cart");
        }

        carts.addEntry(cartId, entry.getVariantId(), 1);
        Wishlist list = entry.getWishlist();
        list.remove(entry);
        return view(list);
    }

    // ------------------------------------------------------------- internals

    /** Created on first use, so a new customer never sees an error for an empty list. */
    private Wishlist defaultListFor(UUID customerId) {
        return wishlists.findByCustomerIdAndDefaultListTrue(customerId)
            .orElseGet(() -> wishlists.save(new Wishlist(customerId)));
    }

    private Wishlist requireList(UUID customerId, UUID wishlistId) {
        return wishlists.findByIdAndCustomerId(wishlistId, customerId)
            .orElseThrow(() -> BusinessException.notFound("Wishlist", wishlistId));
    }

    private WishlistEntry requireEntry(UUID customerId, UUID entryId) {
        return entries.findByIdAndCustomerId(entryId, customerId)
            .orElseThrow(() -> BusinessException.notFound("WishlistEntry", entryId));
    }

    private static String requireName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw BusinessException.unprocessable("wishlist.name_required", "Give the list a name");
        }
        if (trimmed.length() > 120) {
            throw BusinessException.unprocessable("wishlist.name_too_long",
                "A wishlist name is 120 characters or fewer");
        }
        return trimmed;
    }

    private WishlistSummary summarise(Wishlist list) {
        // Newest first per @OrderBy on the entity, so the first entry is
        // exactly the one most recently saved to this list.
        String cover = list.getEntries().stream().findFirst()
            .flatMap(this::coverFor)
            .orElse(null);
        return new WishlistSummary(list.getId(), list.getName(), list.isDefaultList(),
            list.getEntries().size(), cover);
    }

    private Optional<String> coverFor(WishlistEntry entry) {
        return products.findById(entry.getProductId())
            .map(product -> imageFor(product.code(), entry.getVariantId()));
    }

    /**
     * Falls back from a variant's own photo to the style's, the same as a
     * product page's gallery does — a size chosen for a colourway that has no
     * shot of its own should not show as an empty tile.
     */
    private String imageFor(String productCode, UUID variantId) {
        return media.galleryFor(productCode, variantId, "grid").stream()
            .findFirst().map(MediaView::url).orElse(null);
    }

    private WishlistView view(Wishlist list) {
        List<WishlistView.WishlistItem> items = list.getEntries().stream()
            .map(this::toItem)
            .filter(Objects::nonNull)
            .toList();
        return new WishlistView(list.getId(), list.getName(), items);
    }

    private WishlistView.WishlistItem toItem(WishlistEntry entry) {
        // A saved product that has since been withdrawn is dropped from the view
        // rather than shown as a dead tile.
        var product = products.findById(entry.getProductId()).orElse(null);
        if (product == null) return null;

        VariantSummary variant = entry.getVariantId() == null
            ? null
            : products.findVariant(entry.getVariantId()).orElse(null);

        // Resolved now, not at save time: the reason to revisit a wishlist is to
        // find out whether the price has moved.
        Optional<ResolvedPrice> price = prices.resolve(new PriceQuery(
            entry.getVariantId(), product.id(), null, Set.of(), null, "INR", 1, Instant.now()));

        return new WishlistView.WishlistItem(
            entry.getId(), product.code(), product.name(),
            imageFor(product.code(), entry.getVariantId()),
            entry.getVariantId(), variant == null ? null : variant.sku(),
            price.map(p -> p.amount().amount()).orElse(null),
            price.map(p -> p.mrp() == null ? null : p.mrp().amount()).orElse(null),
            price.map(ResolvedPrice::discountPercent).orElse(null),
            price.isPresent() && "ACTIVE".equals(product.status()),
            entry.getAddedAt());
    }
}
