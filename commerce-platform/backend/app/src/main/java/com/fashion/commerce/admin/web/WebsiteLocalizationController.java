package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreOperationsService;
import com.fashion.commerce.store.api.WebsiteLocalizationService.CurrencyAssignment;
import com.fashion.commerce.store.api.WebsiteLocalizationService.LanguageAssignment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** A website's assigned languages and currencies — see {@code WebsiteLocalizationService}'s own javadoc. */
@RestController
@RequestMapping("/admin/v1/websites/{websiteId}")
class WebsiteLocalizationController {

    private final StoreOperationsService operations;

    WebsiteLocalizationController(StoreOperationsService operations) {
        this.operations = operations;
    }

    record LocaleRequest(@NotBlank String locale) {}
    record CurrencyRequest(@NotBlank String currency) {}
    record EnabledRequest(boolean enabled) {}

    @GetMapping("/languages")
    List<LanguageAssignment> languages(@PathVariable UUID websiteId) {
        return operations.listLanguages(websiteId);
    }

    @PostMapping("/languages")
    void addLanguage(@PathVariable UUID websiteId, @Valid @RequestBody LocaleRequest request) {
        operations.addLanguage(websiteId, request.locale());
    }

    @DeleteMapping("/languages/{locale}")
    void removeLanguage(@PathVariable UUID websiteId, @PathVariable String locale) {
        operations.removeLanguage(websiteId, locale);
    }

    @PatchMapping("/languages/{locale}/default")
    void setDefaultLanguage(@PathVariable UUID websiteId, @PathVariable String locale) {
        operations.setDefaultLanguage(websiteId, locale);
    }

    @PatchMapping("/languages/{locale}/enabled")
    void setLanguageEnabled(@PathVariable UUID websiteId, @PathVariable String locale,
                            @RequestBody EnabledRequest request) {
        operations.setLanguageEnabled(websiteId, locale, request.enabled());
    }

    @GetMapping("/currencies")
    List<CurrencyAssignment> currencies(@PathVariable UUID websiteId) {
        return operations.listCurrencies(websiteId);
    }

    @PostMapping("/currencies")
    void addCurrency(@PathVariable UUID websiteId, @Valid @RequestBody CurrencyRequest request) {
        operations.addCurrency(websiteId, request.currency());
    }

    @DeleteMapping("/currencies/{currency}")
    void removeCurrency(@PathVariable UUID websiteId, @PathVariable String currency) {
        operations.removeCurrency(websiteId, currency);
    }

    @PatchMapping("/currencies/{currency}/default")
    void setDefaultCurrency(@PathVariable UUID websiteId, @PathVariable String currency) {
        operations.setDefaultCurrency(websiteId, currency);
    }

    @PatchMapping("/currencies/{currency}/enabled")
    void setCurrencyEnabled(@PathVariable UUID websiteId, @PathVariable String currency,
                            @RequestBody EnabledRequest request) {
        operations.setCurrencyEnabled(websiteId, currency, request.enabled());
    }
}
