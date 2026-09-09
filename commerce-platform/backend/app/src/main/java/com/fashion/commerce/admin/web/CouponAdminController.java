package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.CouponOperationsService;
import com.fashion.commerce.promotion.api.CouponAdminService;
import com.fashion.commerce.promotion.api.CouponAdminService.CouponDetails;
import com.fashion.commerce.promotion.api.CouponAdminService.CouponView;
import com.fashion.commerce.shared.error.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/** {@code SINGLE_CODE} coupons only — see {@link CouponAdminService} for why. */
@RestController
@RequestMapping("/admin/v1/coupons")
class CouponAdminController {

    private final CouponOperationsService operations;
    private final CouponAdminService coupons;

    CouponAdminController(CouponOperationsService operations, CouponAdminService coupons) {
        this.operations = operations;
        this.coupons = coupons;
    }

    @GetMapping
    List<CouponView> list() {
        return coupons.listAll();
    }

    @GetMapping("/{code}")
    CouponView one(@PathVariable String code) {
        return coupons.find(code).orElseThrow(() -> BusinessException.notFound("Coupon", code));
    }

    record CouponDetailsRequest(@NotBlank String name, boolean active, Instant startAt, Instant endAt,
                                Integer maxTotalRedemptions, Integer maxRedemptionsPerCustomer,
                                List<String> promotionCodes) {
        CouponDetails toDetails() {
            return new CouponDetails(name, active, startAt, endAt, maxTotalRedemptions,
                maxRedemptionsPerCustomer, promotionCodes == null ? List.of() : promotionCodes);
        }
    }

    record CreateCouponRequest(@NotBlank String code, @Valid CouponDetailsRequest details) {}

    @PostMapping
    CouponView create(@Valid @RequestBody CreateCouponRequest request) {
        return operations.create(request.code(), request.details().toDetails());
    }

    @PutMapping("/{code}")
    void update(@PathVariable String code, @Valid @RequestBody CouponDetailsRequest request) {
        operations.update(code, request.toDetails());
    }

    @PostMapping("/{code}/activate")
    void activate(@PathVariable String code) {
        operations.activate(code);
    }

    @PostMapping("/{code}/deactivate")
    void deactivate(@PathVariable String code) {
        operations.deactivate(code);
    }
}
