package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.PromotionOperationsService;
import com.fashion.commerce.promotion.api.PromotionAdminService;
import com.fashion.commerce.promotion.api.PromotionAdminService.Mechanic;
import com.fashion.commerce.promotion.api.PromotionAdminService.PromotionDetailView;
import com.fashion.commerce.promotion.api.PromotionAdminService.PromotionDetails;
import com.fashion.commerce.promotion.api.PromotionAdminService.PromotionSummary;
import com.fashion.commerce.shared.error.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Authors promotions in the four mechanic shapes this platform can evaluate.
 * See {@link PromotionAdminService} for why this is not a JSON rule editor.
 */
@RestController
@RequestMapping("/admin/v1/promotions")
class PromotionAdminController {

    private final PromotionOperationsService operations;
    private final PromotionAdminService promotions;

    PromotionAdminController(PromotionOperationsService operations, PromotionAdminService promotions) {
        this.operations = operations;
        this.promotions = promotions;
    }

    @GetMapping
    List<PromotionSummary> list() {
        return promotions.listAll();
    }

    @GetMapping("/{code}")
    PromotionDetailView one(@PathVariable String code) {
        return promotions.find(code).orElseThrow(() -> BusinessException.notFound("Promotion", code));
    }

    record MechanicRequest(BigDecimal minOrderValue, BigDecimal percentOff, BigDecimal percentOffCap,
                           BigDecimal amountOff, boolean freeDelivery) {
        Mechanic toMechanic() {
            return new Mechanic(minOrderValue, percentOff, percentOffCap, amountOff, freeDelivery);
        }
    }

    record PromotionDetailsRequest(@NotBlank String name, String description, String firedMessage,
                                   String potentialMessage, int priority, Instant startAt, Instant endAt,
                                   boolean excludeFromDisplay, List<UUID> storeIds,
                                   @Valid MechanicRequest mechanic) {
        PromotionDetails toDetails() {
            return new PromotionDetails(name, description, firedMessage, potentialMessage, priority,
                startAt, endAt, excludeFromDisplay, storeIds == null ? List.of() : storeIds,
                mechanic.toMechanic());
        }
    }

    record CreatePromotionRequest(@NotBlank String code, @Valid PromotionDetailsRequest details) {}

    @PostMapping
    PromotionSummary create(@Valid @RequestBody CreatePromotionRequest request) {
        return operations.create(request.code(), request.details().toDetails());
    }

    @PutMapping("/{code}")
    void update(@PathVariable String code, @Valid @RequestBody PromotionDetailsRequest request) {
        operations.update(code, request.toDetails());
    }

    @PostMapping("/{code}/publish")
    void publish(@PathVariable String code) {
        operations.publish(code);
    }

    @PostMapping("/{code}/deactivate")
    void deactivate(@PathVariable String code) {
        operations.deactivate(code);
    }

    @PostMapping("/{code}/archive")
    void archive(@PathVariable String code) {
        operations.archive(code);
    }
}
