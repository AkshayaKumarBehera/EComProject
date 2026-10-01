package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreOperationsService;
import com.fashion.commerce.store.api.WebsiteAdminService.CreateCommand;
import com.fashion.commerce.store.api.WebsiteAdminService.UpdateCommand;
import com.fashion.commerce.store.api.WebsiteAdminService.WebsitePage;
import com.fashion.commerce.store.api.WebsiteAdminService.WebsiteView;
import com.fashion.commerce.store.api.WebsiteStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * A Website is a customer-facing storefront belonging to a Store — see
 * {@code WebsiteAdminService}'s own javadoc for why it's modeled separately
 * from Store. List/create are nested under the owning store; get/update/
 * status live at the flat {@code /admin/v1/websites/{id}} path, since a
 * website is addressed by its own id everywhere else it's referenced
 * (checkout, media, etc.) — the same split the spec itself asks for.
 */
@RestController
class WebsiteAdminController {

    private final StoreOperationsService operations;

    WebsiteAdminController(StoreOperationsService operations) {
        this.operations = operations;
    }

    @GetMapping("/admin/v1/stores/{storeId}/websites")
    WebsitePage listByStore(@PathVariable UUID storeId,
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "20") int size) {
        return operations.listWebsites(storeId, page, size);
    }

    record CreateWebsiteRequest(
        @NotBlank String code, @NotBlank String name, String websiteType,
        @NotBlank String domain, @NotBlank String baseUrl, String secureUrl,
        @NotBlank String defaultLocale, @NotBlank String defaultCurrency,
        @NotBlank String country, String region, String timezone,
        String contactEmail, String contactPhone, UUID logoMediaId, UUID faviconMediaId,
        /** Null or blank inherits the store's theme. */
        String themeCode, String seoTitle, String seoDescription,
        boolean checkoutEnabled, boolean guestCheckoutEnabled, boolean customerRegistrationEnabled) {}

    @PostMapping("/admin/v1/stores/{storeId}/websites")
    WebsiteView create(@PathVariable UUID storeId, @Valid @RequestBody CreateWebsiteRequest request) {
        return operations.createWebsite(storeId, new CreateCommand(request.code(), request.name(),
            request.websiteType(), request.domain(), request.baseUrl(), request.secureUrl(),
            request.defaultLocale(), request.defaultCurrency(), request.country(), request.region(),
            request.timezone(), request.contactEmail(), request.contactPhone(), request.logoMediaId(),
            request.faviconMediaId(), request.themeCode(), request.seoTitle(),
            request.seoDescription(),
            request.checkoutEnabled(), request.guestCheckoutEnabled(), request.customerRegistrationEnabled()));
    }

    @GetMapping("/admin/v1/websites/{websiteId}")
    WebsiteView get(@PathVariable UUID websiteId) {
        return operations.getWebsite(websiteId);
    }

    record UpdateWebsiteRequest(
        long expectedVersion, @NotBlank String name, String websiteType,
        @NotBlank String domain, @NotBlank String baseUrl, String secureUrl,
        @NotBlank String defaultLocale, @NotBlank String defaultCurrency,
        @NotBlank String country, String region, String timezone,
        String contactEmail, String contactPhone, UUID logoMediaId, UUID faviconMediaId,
        /** Null or blank inherits the store's theme. */
        String themeCode, String seoTitle, String seoDescription,
        boolean checkoutEnabled, boolean guestCheckoutEnabled, boolean customerRegistrationEnabled) {}

    @PutMapping("/admin/v1/websites/{websiteId}")
    WebsiteView update(@PathVariable UUID websiteId, @Valid @RequestBody UpdateWebsiteRequest request) {
        return operations.updateWebsite(websiteId, new UpdateCommand(request.expectedVersion(),
            request.name(), request.websiteType(), request.domain(), request.baseUrl(),
            request.secureUrl(), request.defaultLocale(), request.defaultCurrency(), request.country(),
            request.region(), request.timezone(), request.contactEmail(), request.contactPhone(),
            request.logoMediaId(), request.faviconMediaId(), request.themeCode(), request.seoTitle(),
            request.seoDescription(),
            request.checkoutEnabled(), request.guestCheckoutEnabled(), request.customerRegistrationEnabled()));
    }

    record StatusRequest(@NotBlank String status) {}

    @PatchMapping("/admin/v1/websites/{websiteId}/status")
    WebsiteView changeStatus(@PathVariable UUID websiteId, @Valid @RequestBody StatusRequest request) {
        return operations.changeWebsiteStatus(websiteId, WebsiteStatus.valueOf(request.status()));
    }
}
