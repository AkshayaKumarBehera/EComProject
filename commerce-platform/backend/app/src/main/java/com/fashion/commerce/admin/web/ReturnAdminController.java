package com.fashion.commerce.admin.web;

import com.fashion.commerce.sales.api.ReturnCommands;
import com.fashion.commerce.sales.api.ReturnService;
import com.fashion.commerce.sales.api.ReturnService.AdminReturnPage;
import com.fashion.commerce.sales.api.ReturnView;
import com.fashion.commerce.shared.security.CurrentStaff;
import com.fashion.commerce.user.api.StaffAudit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Processing returns.
 *
 * <p>Split by role: customer service decides whether a return is accepted and
 * arranges collection, while inspection and the refund itself sit with the
 * warehouse and require INVENTORY — the person who wants the customer to be
 * happy should not also be the one certifying that the garment came back
 * resellable.
 */
@RestController
@RequestMapping("/admin/v1/returns")
class ReturnAdminController {

    private final ReturnService returns;
    private final StaffAudit audit;

    ReturnAdminController(ReturnService returns, StaffAudit audit) {
        this.returns = returns;
        this.audit = audit;
    }

    record RejectRequest(@NotBlank String reason) {}
    record PickupRequest(@NotBlank String carrier, @NotBlank String trackingId) {}
    record InspectionResult(@NotNull UUID returnEntryId, boolean passed, String note) {}
    record InspectRequest(@NotEmpty List<InspectionResult> results, String note) {}

    @GetMapping
    AdminReturnPage all(@RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "20") int size) {
        return returns.findAll(page, size);
    }

    @GetMapping("/{code}")
    ReturnView one(@PathVariable String code) {
        return returns.byCode(code);
    }

    @PostMapping("/{code}/approve")
    @Transactional
    ReturnView approve(@PathVariable String code) {
        ReturnView view = returns.approve(code);
        audit.record("RETURN_APPROVED", "RETURN", code, Map.of());
        return view;
    }

    @PostMapping("/{code}/reject")
    @Transactional
    ReturnView reject(@PathVariable String code, @Valid @RequestBody RejectRequest request) {
        ReturnView view = returns.reject(code, request.reason());
        audit.record("RETURN_REJECTED", "RETURN", code, Map.of("reason", request.reason()));
        return view;
    }

    @PostMapping("/{code}/pickup")
    @Transactional
    ReturnView pickup(@PathVariable String code, @Valid @RequestBody PickupRequest request) {
        ReturnView view = returns.schedulePickup(code, request.carrier(), request.trackingId());
        audit.record("RETURN_PICKUP_SCHEDULED", "RETURN", code,
            Map.of("carrier", request.carrier(), "tracking", request.trackingId()));
        return view;
    }

    @PostMapping("/{code}/in-transit")
    ReturnView inTransit(@PathVariable String code) {
        return returns.markInTransit(code);
    }

    record ReceiveRequest(UUID warehouseId) {}

    @PostMapping("/{code}/received")
    @Transactional
    ReturnView received(@PathVariable String code, @RequestBody(required = false) ReceiveRequest request) {
        UUID warehouseId = request == null ? null : request.warehouseId();
        ReturnView view = returns.markReceived(code, warehouseId);
        audit.record("RETURN_RECEIVED", "RETURN", code,
            warehouseId == null ? Map.of() : Map.of("warehouseId", warehouseId.toString()));
        return view;
    }

    @PostMapping("/{code}/inspect")
    @Transactional
    ReturnView inspect(@PathVariable String code, @Valid @RequestBody InspectRequest request) {
        String inspector = CurrentStaff.require().email();
        ReturnView view = returns.inspect(code,
            request.results().stream()
                .map(r -> new ReturnCommands.Inspection(r.returnEntryId(), r.passed(), r.note()))
                .toList(),
            inspector, request.note());

        audit.record("RETURN_INSPECTED", "RETURN", code, Map.of(
            "passed", request.results().stream().filter(InspectionResult::passed).count(),
            "failed", request.results().stream().filter(r -> !r.passed()).count()));
        return view;
    }

    @PostMapping("/{code}/refund")
    @Transactional
    ReturnView refund(@PathVariable String code) {
        ReturnView view = returns.refund(code);
        // The credit note number goes in the trail: it is the document a tax
        // query will ask about, and correlating it to a person later is
        // otherwise a join nobody can make.
        audit.record("RETURN_REFUNDED", "RETURN", code, Map.of(
            "amount", String.valueOf(view.refundTotal()),
            "creditNote", String.valueOf(view.creditNoteNumber())));
        return view;
    }
}
