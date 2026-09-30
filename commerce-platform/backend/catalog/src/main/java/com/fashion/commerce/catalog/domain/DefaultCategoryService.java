package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.CategoryAdminView;
import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.catalog.persistence.CatalogRepository;
import com.fashion.commerce.catalog.persistence.CategoryRepository;
import com.fashion.commerce.catalog.persistence.CategoryTranslationRepository;
import com.fashion.commerce.catalog.persistence.ProductRepository;
import com.fashion.commerce.catalog.persistence.ProductTranslationRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
class DefaultCategoryService implements CategoryService {

    private static final String DEFAULT_LOCALE = "en-IN";

    private final CategoryRepository categories;
    private final CatalogRepository catalogs;
    private final ProductRepository products;
    private final ProductTranslationRepository translations;
    private final CategoryTranslationRepository categoryTranslations;
    private final CatalogEvents events;

    DefaultCategoryService(CategoryRepository categories, CatalogRepository catalogs,
                           ProductRepository products,
                           ProductTranslationRepository translations,
                           CategoryTranslationRepository categoryTranslations,
                           CatalogEvents events) {
        this.catalogs = catalogs;
        this.categories = categories;
        this.products = products;
        this.translations = translations;
        this.categoryTranslations = categoryTranslations;
        this.events = events;
    }

    @Override
    @Transactional
    public void rename(String code, String name, String description) {
        categoryTranslations.upsert(require(code).getId(), DEFAULT_LOCALE, name, description);
    }

    @Override
    @Transactional
    public void archive(String code) {
        require(code).archive();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryAdminView> listAll() {
        return categories.findAll().stream()
            .sorted(Comparator.comparing(Category::getCode))
            .map(c -> {
                var copy = categoryTranslations.copyOf(c.getId(), DEFAULT_LOCALE);
                return new CategoryAdminView(c.getId(), c.getCode(),
                    copy != null ? copy.name() : c.getCode(), copy != null ? copy.description() : null,
                    c.getStatus(), c.getPosition(),
                    c.getParents().stream().map(Category::getCode).sorted().toList());
            })
            .toList();
    }

    @Override
    @Transactional
    public UUID create(String code) {
        return create(code, null);
    }

    @Override
    @Transactional
    public UUID create(String code, String catalogCode) {
        categories.findByCode(code).ifPresent(c -> {
            throw BusinessException.conflict("category.exists", "Category " + code + " already exists");
        });
        return categories.save(new Category(code, catalogFor(catalogCode))).getId();
    }

    /**
     * @param catalogCode null means "the default catalog", which is how a caller
     *        that has no opinion — most of them — still produces a category that
     *        belongs somewhere. A category cannot exist outside a catalog.
     */
    private Catalog catalogFor(String catalogCode) {
        if (catalogCode == null || catalogCode.isBlank()) {
            return catalogs.findByDefaultCatalogTrue().orElseThrow(() ->
                BusinessException.unprocessable("catalog.no_default",
                    "No default catalog is set, so there is nowhere to put a category "
                    + "created without naming one"));
        }
        return catalogs.findByCode(catalogCode).orElseThrow(() ->
            BusinessException.notFound("catalog.not_found", "No catalog " + catalogCode));
    }

    @Override
    @Transactional
    public void addParent(String childCode, String parentCode) {
        Category child = require(childCode);
        Category parent = require(parentCode);

        if (child.getId().equals(parent.getId())) {
            throw BusinessException.unprocessable("category.cycle",
                "A category cannot be its own parent: " + childCode);
        }
        // The proposed parent must not already sit below the child. Checking
        // descendants of the CHILD (rather than ancestors of the parent) catches
        // the case in one query regardless of how deep the existing path runs.
        if (categories.findDescendantIds(child.getId()).contains(parent.getId())) {
            throw BusinessException.unprocessable("category.cycle",
                "Making %s a parent of %s would create a cycle".formatted(parentCode, childCode));
        }
        child.linkParent(parent);
    }

    @Override
    @Transactional
    public void removeParent(String childCode, String parentCode) {
        require(childCode).unlinkParent(require(parentCode));
    }

    /** Positions are spaced so a later insertion has somewhere to go without a full renumber. */
    private static final int STEP = 10;

    @Override
    @Transactional
    public void orderDepartments(List<String> codes) {
        requireCompleteOrder(codes, categories.findRootCodes(), "department");

        int position = STEP;
        for (String code : codes) {
            require(code).moveTo(position);
            position += STEP;
        }
    }

    @Override
    @Transactional
    public void orderChildren(String parentCode, List<String> childCodes) {
        Category parent = require(parentCode);
        requireCompleteOrder(childCodes, categories.findChildCodes(parent.getId()),
            "child of " + parentCode);

        int position = STEP;
        for (String code : childCodes) {
            categories.moveChild(require(code).getId(), parent.getId(), position);
            position += STEP;
        }
    }

    /**
     * Rejects an ordering that is not a permutation of what is actually there.
     *
     * <p>Named explicitly in the message rather than reported as a generic
     * validation error: the caller is a person rearranging a menu, and "you left
     * out sale" is something they can act on. Silently accepting a partial list
     * would leave the missing categories at their old positions, interleaved
     * with the new order.
     */
    private void requireCompleteOrder(List<String> given, List<String> actual, String what) {
        if (new HashSet<>(given).size() != given.size()) {
            throw BusinessException.unprocessable("category.order_duplicate",
                "The same " + what + " is listed twice");
        }
        Set<String> missing = new LinkedHashSet<>(actual);
        missing.removeAll(given);
        if (!missing.isEmpty()) {
            throw BusinessException.unprocessable("category.order_incomplete",
                "The order must name every " + what + "; missing " + missing);
        }
        Set<String> unknown = new LinkedHashSet<>(given);
        unknown.removeAll(actual);
        if (!unknown.isEmpty()) {
            throw BusinessException.unprocessable("category.order_unknown",
                unknown + " is not a " + what);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> descendantsOf(String code) {
        return categories.findDescendantIds(require(code).getId());
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> ancestorsOf(String code) {
        return categories.findAncestorIds(require(code).getId());
    }

    @Override
    @Transactional
    public void assignProduct(String productCode, String categoryCode) {
        Product product = products.findByCode(productCode)
            .orElseThrow(() -> BusinessException.notFound("Product", productCode));
        product.assignTo(require(categoryCode));
        // Category membership decides which listings a product appears in, so a
        // projection that missed this would keep it in the wrong aisle.
        events.changed(product.getId(), productCode, "categories");
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductSummary> productsIn(String categoryCode, boolean includeSubcategories) {
        Category category = require(categoryCode);
        Set<UUID> scope = includeSubcategories
            ? categories.findDescendantIds(category.getId())
            : Set.of(category.getId());

        return products.findByCategoryIdIn(scope).stream()
            .map(p -> new ProductSummary(p.getId(), p.getCode(),
                translations.displayName(p.getId()), p.getStatus(), p.getGender()))
            .toList();
    }

    private Category require(String code) {
        return categories.findByCode(code)
            .orElseThrow(() -> BusinessException.notFound("Category", code));
    }
}
