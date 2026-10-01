package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MarketOperationsService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.MarketAdminService;
import com.fashion.commerce.store.api.MarketAdminService.MarketCommand;
import com.fashion.commerce.store.api.MarketAdminService.MarketView;
import com.fashion.commerce.store.api.MarketStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Reusable Market definitions — the geography, not how any website uses it.
 *
 * <p>Website-specific configuration lives on {@code WebsiteMarket} and is
 * deliberately absent here: a Market is shared, and putting one website's
 * currency choice on it would make that choice everyone's.
 */
@RestController
@RequestMapping("/admin/v1/markets")
class MarketAdminController {

    private final MarketAdminService markets;
    private final MarketOperationsService operations;

    MarketAdminController(MarketAdminService markets, MarketOperationsService operations) {
        this.markets = markets;
        this.operations = operations;
    }

    @GetMapping
    List<MarketView> list() {
        return markets.list();
    }

    @GetMapping("/{marketId}")
    MarketView one(@PathVariable UUID marketId) {
        return markets.find(marketId)
            .orElseThrow(() -> BusinessException.notFound("Market", marketId.toString()));
    }

    // A code is an identifier operators type and quote, so it is constrained to
    // what stays readable in a URL and a spreadsheet.
    record CreateMarketRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]{0,59}") String code,
        @NotBlank String name,
        @Pattern(regexp = "[A-Z]{2}") String defaultCountry,
        @Pattern(regexp = "[A-Za-z]{3}") String defaultCurrency,
        String defaultLanguage, String timezone,
        // Ignored on create — there is no prior version to conflict with — and
        // required on update, where it is the reload-and-reapply guard every
        // other admin write in this codebase uses.
        long expectedVersion) {

        MarketCommand toCommand() {
            return new MarketCommand(name, defaultCountry, defaultCurrency,
                defaultLanguage, timezone, expectedVersion);
        }
    }

    @PostMapping
    MarketView create(@Valid @RequestBody CreateMarketRequest request) {
        return operations.createMarket(request.code(), request.toCommand());
    }

    @PutMapping("/{marketId}")
    MarketView update(@PathVariable UUID marketId,
                      @Valid @RequestBody CreateMarketRequest request) {
        return operations.updateMarket(marketId, request.toCommand());
    }

    record StatusRequest(@NotNull MarketStatus status) {}

    @PatchMapping("/{marketId}/status")
    MarketView changeStatus(@PathVariable UUID marketId,
                            @Valid @RequestBody StatusRequest request) {
        return operations.changeMarketStatus(marketId, request.status());
    }

    // ------------------------------------------------------------- countries

    @GetMapping("/{marketId}/countries")
    List<MarketAdminService.CountryView> countries(@PathVariable UUID marketId) {
        return one(marketId).countries();
    }

    record AddCountryRequest(@NotBlank @Pattern(regexp = "[A-Z]{2}") String countryCode,
                             boolean isDefault) {}

    @PostMapping("/{marketId}/countries")
    MarketView addCountry(@PathVariable UUID marketId,
                          @Valid @RequestBody AddCountryRequest request) {
        return operations.addCountry(marketId, request.countryCode(), request.isDefault());
    }

    @PatchMapping("/{marketId}/countries/{countryCode}/default")
    MarketView setDefaultCountry(@PathVariable UUID marketId, @PathVariable String countryCode) {
        return operations.setDefaultCountry(marketId, countryCode);
    }

    @DeleteMapping("/{marketId}/countries/{countryCode}")
    MarketView removeCountry(@PathVariable UUID marketId, @PathVariable String countryCode) {
        return operations.removeCountry(marketId, countryCode);
    }
}
