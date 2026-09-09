package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.StoreOperationsService;
import com.fashion.commerce.store.api.WebsiteDomainService.DomainView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** A website's bound domains — see {@code WebsiteDomainService}'s own javadoc for the primary/mirror model. */
@RestController
@RequestMapping("/admin/v1/websites/{websiteId}/domains")
class WebsiteDomainController {

    private final StoreOperationsService operations;

    WebsiteDomainController(StoreOperationsService operations) {
        this.operations = operations;
    }

    @GetMapping
    List<DomainView> list(@PathVariable UUID websiteId) {
        return operations.listDomains(websiteId);
    }

    record DomainRequest(@NotBlank String domain) {}

    @PostMapping
    DomainView add(@PathVariable UUID websiteId, @Valid @RequestBody DomainRequest request) {
        return operations.addDomain(websiteId, request.domain());
    }

    @DeleteMapping("/{domainId}")
    void remove(@PathVariable UUID websiteId, @PathVariable UUID domainId) {
        operations.removeDomain(websiteId, domainId);
    }

    @PatchMapping("/{domainId}/primary")
    DomainView setPrimary(@PathVariable UUID websiteId, @PathVariable UUID domainId) {
        return operations.setPrimaryDomain(websiteId, domainId);
    }

    @PostMapping("/{domainId}/verify")
    DomainView verify(@PathVariable UUID websiteId, @PathVariable UUID domainId) {
        return operations.verifyDomain(websiteId, domainId);
    }
}
