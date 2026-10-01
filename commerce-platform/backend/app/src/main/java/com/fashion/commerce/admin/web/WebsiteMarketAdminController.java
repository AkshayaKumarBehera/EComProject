package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MarketOperationsService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver;
import com.fashion.commerce.store.api.EffectiveCommerceConfigurationResolver.EffectiveConfiguration;
import com.fashion.commerce.store.api.WebsiteMarketAdminService;
import com.fashion.commerce.store.api.WebsiteMarketAdminService.Configuration;
import com.fashion.commerce.store.api.WebsiteMarketAdminService.WebsiteMarketView;
import com.fashion.commerce.store.api.WebsiteMarketReadinessService;
import com.fashion.commerce.store.api.WebsiteMarketReadinessService.ReadinessReport;
import com.fashion.commerce.store.api.WebsiteMarketStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * How one Website uses a Market: assignment, configuration, and the two reads an
 * operator needs before switching it on.
 */
@RestController
@RequestMapping("/admin/v1/websites/{websiteId}/markets")
class WebsiteMarketAdminController {

    private final WebsiteMarketAdminService websiteMarkets;
    private final MarketOperationsService operations;
    private final EffectiveCommerceConfigurationResolver configuration;
    private final WebsiteMarketReadinessService readiness;

    WebsiteMarketAdminController(WebsiteMarketAdminService websiteMarkets,
                                 MarketOperationsService operations,
                                 EffectiveCommerceConfigurationResolver configuration,
                                 WebsiteMarketReadinessService readiness) {
        this.websiteMarkets = websiteMarkets;
        this.operations = operations;
        this.configuration = configuration;
        this.readiness = readiness;
    }

    @GetMapping
    List<WebsiteMarketView> list(@PathVariable UUID websiteId) {
        return websiteMarkets.list(websiteId);
    }

    @GetMapping("/{websiteMarketId}")
    WebsiteMarketView one(@PathVariable UUID websiteId, @PathVariable UUID websiteMarketId) {
        return websiteMarkets.find(websiteId, websiteMarketId)
            .orElseThrow(() -> BusinessException.notFound("WebsiteMarket", websiteMarketId.toString()));
    }

    record AssignRequest(@NotNull UUID marketId) {}

    @PostMapping
    WebsiteMarketView assign(@PathVariable UUID websiteId,
                             @Valid @RequestBody AssignRequest request) {
        return operations.assign(websiteId, request.marketId());
    }

    // Null currency or language means inherit, which is a decision an operator
    // makes deliberately — so the fields are nullable rather than @NotBlank.
    record ConfigureRequest(String defaultCurrency, String defaultLanguage, long expectedVersion) {}

    @PutMapping("/{websiteMarketId}")
    WebsiteMarketView configure(@PathVariable UUID websiteId, @PathVariable UUID websiteMarketId,
                                @Valid @RequestBody ConfigureRequest request) {
        return operations.configure(websiteId, websiteMarketId,
            new Configuration(request.defaultCurrency(), request.defaultLanguage(),
                request.expectedVersion()));
    }

    record StatusRequest(@NotNull WebsiteMarketStatus status) {}

    @PatchMapping("/{websiteMarketId}/status")
    WebsiteMarketView changeStatus(@PathVariable UUID websiteId, @PathVariable UUID websiteMarketId,
                                   @Valid @RequestBody StatusRequest request) {
        return operations.changeStatus(websiteId, websiteMarketId, request.status());
    }

    @PatchMapping("/{websiteMarketId}/default")
    WebsiteMarketView setDefault(@PathVariable UUID websiteId, @PathVariable UUID websiteMarketId) {
        return operations.setDefault(websiteId, websiteMarketId);
    }

    @DeleteMapping("/{websiteMarketId}")
    void remove(@PathVariable UUID websiteId, @PathVariable UUID websiteMarketId) {
        operations.remove(websiteId, websiteMarketId);
    }

    // ------------------------------------------------- effective / readiness

    /**
     * What this market actually resolves to, and which level decided each value.
     *
     * <p>The source is the point (§34). "Why is this market showing USD" is
     * otherwise answerable only by reading the resolver's source, and the answer
     * — store default, website default, or the market's own — changes what an
     * operator should go and fix.
     *
     * <p>Uses the configuration view of the resolver, so a draft market can be
     * inspected before it is activated.
     */
    @GetMapping("/{websiteMarketId}/effective-configuration")
    Map<String, Object> effectiveConfiguration(@PathVariable UUID websiteId,
                                               @PathVariable UUID websiteMarketId) {
        one(websiteId, websiteMarketId);   // 404s a market that is not this website's
        EffectiveConfiguration effective = configuration.resolveForConfiguration(websiteMarketId);

        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("currency", sourced(effective.currency()));
        body.put("language", sourced(effective.language()));
        body.put("country", sourced(effective.country()));
        body.put("guestCheckout", sourced(effective.guestCheckout()));
        body.put("customerRegistration", sourced(effective.customerRegistration()));
        body.put("checkoutEnabled", sourced(effective.checkoutEnabled()));
        body.put("returnWindowDays", sourced(effective.returnWindowDays()));
        body.put("supportedCurrencies", effective.supportedCurrencies());
        body.put("supportedLanguages", effective.supportedLanguages());
        body.put("supportedCountries", effective.supportedCountries());
        return body;
    }

    /**
     * A HashMap rather than {@code Map.of}, which rejects null values — and a
     * null value is precisely what this endpoint must show for a market that
     * offers no currency yet.
     */
    private static Map<String, Object> sourced(
            EffectiveCommerceConfigurationResolver.Resolved<?> resolved) {
        Map<String, Object> entry = new java.util.HashMap<>();
        entry.put("value", resolved.value());
        entry.put("source", resolved.source().name());
        return entry;
    }

    /**
     * Whether this market can go live, and what is missing.
     *
     * <p>A read, never a gate: it reports, and only activation consults it. See
     * {@link WebsiteMarketReadinessService} on why anything stricter creates the
     * circular activation §35 warns about.
     */
    @GetMapping("/{websiteMarketId}/readiness")
    ReadinessReport readiness(@PathVariable UUID websiteId, @PathVariable UUID websiteMarketId) {
        one(websiteId, websiteMarketId);
        return readiness.evaluate(websiteMarketId);
    }
}
