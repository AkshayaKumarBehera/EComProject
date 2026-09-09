package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.PromotionOperationsService;
import com.fashion.commerce.promotion.api.PromotionAdminService;
import com.fashion.commerce.promotion.api.PromotionAdminService.PromotionSummary;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Which promotions run on a store — the reverse of the promotion editor's
 * own {@code storeIds} field. See {@code PromotionOperationsService.assignStore}'s
 * own javadoc for the one real consequence of assigning from here: it edits
 * the promotion, so a currently live one moves to {@code MODIFIED} and needs
 * republishing.
 */
@RestController
@RequestMapping("/admin/v1/stores/{storeId}/promotions")
class StorePromotionController {

    private final PromotionOperationsService operations;
    private final PromotionAdminService promotions;

    StorePromotionController(PromotionOperationsService operations, PromotionAdminService promotions) {
        this.operations = operations;
        this.promotions = promotions;
    }

    @GetMapping
    List<PromotionSummary> assigned(@PathVariable UUID storeId) {
        return promotions.listByStore(storeId);
    }

    @GetMapping("/available")
    List<PromotionSummary> available(@PathVariable UUID storeId) {
        return promotions.listAll();
    }

    @PostMapping("/{code}")
    void assign(@PathVariable UUID storeId, @PathVariable String code) {
        operations.assignStore(code, storeId);
    }

    @DeleteMapping("/{code}")
    void unassign(@PathVariable UUID storeId, @PathVariable String code) {
        operations.unassignStore(code, storeId);
    }
}
