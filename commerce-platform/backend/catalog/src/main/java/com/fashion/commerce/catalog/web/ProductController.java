package com.fashion.commerce.catalog.web;

import com.fashion.commerce.catalog.api.CategoryService;
import com.fashion.commerce.catalog.api.ProductQueryService;
import com.fashion.commerce.catalog.api.ProductSummary;
import com.fashion.commerce.shared.context.StoreContext;
import com.fashion.commerce.shared.context.StoreContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/storefront/v1/products")
class ProductController {

    private final ProductQueryService products;
    private final CategoryService categories;
    private final StoreDirectory stores;

    ProductController(ProductQueryService products, CategoryService categories,
                      StoreDirectory stores) {
        this.products = products;
        this.categories = categories;
        this.stores = stores;
    }

    @GetMapping("/{code}")
    ProductSummary get(@PathVariable String code) {
        // Store scoping is mandatory, not optional: resolving the product without
        // it would serve one brand's unreleased catalogue from another's domain.
        return products.findByCodeInStore(code, currentStoreId())
            .orElseThrow(() -> BusinessException.notFound("Product", code));
    }

    @GetMapping("/by-category/{categoryCode}")
    List<ProductSummary> byCategory(@PathVariable String categoryCode,
                                    @RequestParam(defaultValue = "true") boolean includeSubcategories) {
        StoreContextHolder.require();
        return categories.productsIn(categoryCode, includeSubcategories);
    }

    private UUID currentStoreId() {
        StoreContext ctx = StoreContextHolder.require();
        return stores.idForCode(ctx.storeCode())
            .orElseThrow(() -> BusinessException.notFound("Store", ctx.storeCode()));
    }
}
