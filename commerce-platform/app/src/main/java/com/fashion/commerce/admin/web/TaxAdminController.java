package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MerchandisingService;
import com.fashion.commerce.pricing.api.TaxAdminService;
import com.fashion.commerce.pricing.api.TaxAdminService.TaxClassView;
import com.fashion.commerce.pricing.api.TaxAdminService.TaxRateView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** GST slabs and their rate schedules. Rates are append-only — see {@link TaxAdminService}'s own note. */
@RestController
@RequestMapping("/admin/v1/tax")
class TaxAdminController {

    private final MerchandisingService merchandising;
    private final TaxAdminService tax;

    TaxAdminController(MerchandisingService merchandising, TaxAdminService tax) {
        this.merchandising = merchandising;
        this.tax = tax;
    }

    @GetMapping("/classes")
    List<TaxClassView> classes() {
        return tax.listClasses();
    }

    record CreateTaxClassRequest(@NotBlank String code, @NotBlank String name, String hsnCode) {}

    @PostMapping("/classes")
    TaxClassView createClass(@Valid @RequestBody CreateTaxClassRequest request) {
        return merchandising.createTaxClass(request.code(), request.name(), request.hsnCode());
    }

    record RenameTaxClassRequest(@NotBlank String name, String hsnCode) {}

    @PutMapping("/classes/{code}")
    void renameClass(@PathVariable String code, @Valid @RequestBody RenameTaxClassRequest request) {
        merchandising.renameTaxClass(code, request.name(), request.hsnCode());
    }

    @GetMapping("/classes/{code}/rates")
    List<TaxRateView> rates(@PathVariable String code) {
        return tax.ratesFor(code);
    }

    record AddTaxRateRequest(@NotBlank String country, String region, @NotNull BigDecimal rate,
                             BigDecimal minItemValue, @NotNull Instant validFrom, Instant validTo) {}

    @PostMapping("/classes/{code}/rates")
    TaxRateView addRate(@PathVariable String code, @Valid @RequestBody AddTaxRateRequest request) {
        return merchandising.addTaxRate(code, request.country(), request.region(), request.rate(),
            request.minItemValue(), request.validFrom(), request.validTo());
    }
}
