package com.fashion.commerce.storefront.web;

import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/storefront/v1/product-details")
class ProductDetailController {

    private final StorefrontProductDetails details;

    ProductDetailController(StorefrontProductDetails details) {
        this.details = details;
    }

    @GetMapping("/{code}")
    ProductDetailView get(@PathVariable String code,
                          @RequestParam(required = false) UUID variantId,
                          @RequestParam(defaultValue = "zoom") String imageFormat) {
        return details.detail(code, variantId, imageFormat);
    }
}
