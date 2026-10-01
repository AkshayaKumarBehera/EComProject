package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.ContentOperationsService;
import com.fashion.commerce.content.api.CmsAdminService;
import com.fashion.commerce.content.api.CmsAdminService.ComponentInput;
import com.fashion.commerce.content.api.CmsAdminService.PageDetail;
import com.fashion.commerce.content.api.CmsAdminService.PageInput;
import com.fashion.commerce.content.api.CmsAdminService.PageSummary;
import com.fashion.commerce.shared.error.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Hybris-WCMS-style page authoring plus an idempotent external CMS import surface. */
@RestController
@RequestMapping("/admin/v1/cms/pages")
class CmsAdminController {
    private final CmsAdminService cms;
    private final ContentOperationsService operations;
    private final boolean localAuthoringEnabled;
    private final boolean externalImportEnabled;
    CmsAdminController(CmsAdminService cms, ContentOperationsService operations,
                       @Value("${commerce.content.local-authoring-enabled:true}") boolean localAuthoringEnabled,
                       @Value("${commerce.content.external-import-enabled:true}") boolean externalImportEnabled) {
        this.cms = cms;
        this.operations = operations;
        this.localAuthoringEnabled = localAuthoringEnabled;
        this.externalImportEnabled = externalImportEnabled;
    }

    record ComponentRequest(String id, @NotBlank String type, @NotBlank String name,
                            String slot, int position, Map<String,Object> fields) {
        ComponentInput toInput() { return new ComponentInput(id,type,name,slot,position,fields); }
    }
    /**
     * @param websiteId optional: narrows the page to one site
     * @param websiteMarketId optional: narrows it to one market of that site.
     *        Leaving both unset authors the global page, which is what most
     *        pages are — market-specific content is the exception that adds a
     *        row, not the rule that duplicates every row.
     */
    record PageRequest(@NotNull UUID storeId, UUID websiteId, UUID websiteMarketId,
                       String templateCode,
                       @NotBlank String title, @NotBlank String locale,
                       @NotBlank String pageType, Instant validFrom, Instant validTo,
                       List<@Valid ComponentRequest> components,
                       String externalProvider, String externalId,
                       /* The version the author was editing; omitted on create. */
                       UUID expectedVersionId, long expectedVersion) {
        PageInput toInput() { return new PageInput(storeId,websiteId,websiteMarketId,templateCode,
            title,locale,pageType,validFrom,validTo,
            components==null?List.of():components.stream().map(ComponentRequest::toInput).toList(),
            externalProvider,externalId,expectedVersionId,expectedVersion); }
    }
    record CreateRequest(@NotBlank String code, @Valid @NotNull PageRequest page) {}

    @GetMapping List<PageSummary> list() { return cms.list(); }

    /**
     * The templates a page can be laid out against, with their slots.
     *
     * <p>An editor cannot choose a slot they cannot see, and an unvalidated slot
     * name renders nothing — so the list of real ones has to be reachable.
     */
    @GetMapping("/templates")
    List<CmsAdminService.TemplateView> templates() { return cms.templates(); }
    @GetMapping("/{code}") PageDetail one(@PathVariable String code, @RequestParam UUID storeId,
                                           @RequestParam(required = false) UUID pageId) {
        return (pageId == null ? cms.find(code, storeId) : cms.find(pageId))
            .filter(page -> page.storeId().equals(storeId) && page.code().equals(code))
            .orElseThrow(() -> BusinessException.notFound("CMS page",code));
    }
    @PostMapping PageSummary create(@Valid @RequestBody CreateRequest request) {
        requireLocalAuthoring();
        return operations.create(request.code(),request.page().toInput(),false);
    }
    /** @return what the edit did — saved, or staged against a live page. */
    @PutMapping("/{code}")
    Map<String,String> update(@PathVariable String code,
                              @RequestParam(required = false) UUID pageId,
                              @Valid @RequestBody PageRequest request) {
        requireLocalAuthoring();
        CmsAdminService.EditOutcome outcome = pageId == null
            ? operations.update(code, request.toInput(), false)
            : operations.update(pageId, code, request.toInput(), false);
        return Map.of("outcome", outcome.name());
    }

    /**
     * Stable API for Contentful/Strapi/AEM middleware. PUT is deliberately
     * idempotent: the provider may safely retry delivery after a timeout.
     */
    @PutMapping("/{code}/import")
    PageSummary importPage(@PathVariable String code,@Valid @RequestBody PageRequest request) {
        if (!externalImportEnabled) throw BusinessException.conflict("cms.external_import_disabled",
            "External CMS imports are disabled");
        return cms.find(code,request.storeId()).map(existing -> {
            operations.update(code,request.toInput(),true);
            return cms.list().stream().filter(p -> p.id().equals(existing.id())).findFirst().orElseThrow();
        }).orElseGet(() -> operations.create(code,request.toInput(),true));
    }

    // ------------------------------------------------------------ targeting

    record SegmentRequest(@NotNull UUID storeId, @NotBlank String code, @NotBlank String name,
                          String description, @NotBlank String type, Map<String,Object> rule) {}

    @GetMapping("/segments")
    List<CmsAdminService.SegmentView> segments(@RequestParam UUID storeId) {
        return cms.segments(storeId);
    }

    @PostMapping("/segments")
    CmsAdminService.SegmentView createSegment(@Valid @RequestBody SegmentRequest request) {
        requireLocalAuthoring();
        return operations.createSegment(new CmsAdminService.SegmentInput(request.storeId(),
            request.code(), request.name(), request.description(), request.type(),
            request.rule()));
    }

    record TargetRequest(UUID pageId, @NotNull UUID storeId, @NotBlank String segmentCode,
                         Boolean included, Integer priority) {}

    /**
     * Targets this page's working version. Deliberately not the published one:
     * changing who sees a live page goes through the same approval as changing
     * what it says.
     */
    @PutMapping("/{code}/targets")
    void target(@PathVariable String code, @Valid @RequestBody TargetRequest request) {
        requireLocalAuthoring();
        boolean included = request.included() == null || request.included();
        int priority = request.priority() == null ? 0 : request.priority();
        if (request.pageId() == null) {
            operations.target(code, request.storeId(), request.segmentCode(), included, priority);
        } else {
            operations.target(request.pageId(), code, request.storeId(), request.segmentCode(),
                included, priority);
        }
    }

    @DeleteMapping("/{code}/targets/{segmentCode}")
    void untarget(@PathVariable String code, @PathVariable String segmentCode,
                  @RequestParam UUID storeId, @RequestParam(required = false) UUID pageId) {
        requireLocalAuthoring();
        if (pageId == null) operations.untarget(code, storeId, segmentCode);
        else operations.untarget(pageId, code, storeId, segmentCode);
    }

    record TransitionRequest(UUID pageId, @NotNull UUID storeId) {}

    /** Approval names the version being approved — see CmsAdminService#approve. */
    record ApprovalRequest(UUID pageId, @NotNull UUID storeId,
                           UUID expectedVersionId, long expectedVersion) {}
    /**
     * Puts the staged edit online. Separate from publish, and separately
     * authorised: approving someone else's change to a live page is a different
     * decision from releasing a page that has never been live.
     */
    @PostMapping("/{code}/approve")
    void approve(@PathVariable String code, @Valid @RequestBody ApprovalRequest r) {
        if (r.pageId() == null) {
            operations.approve(code, r.storeId(), r.expectedVersionId(), r.expectedVersion());
        } else {
            operations.approve(r.pageId(), code, r.storeId(), r.expectedVersionId(),
                r.expectedVersion());
        }
    }

    @PostMapping("/{code}/publish") void publish(@PathVariable String code,@Valid @RequestBody TransitionRequest r){requireLocalAuthoring();if(r.pageId()==null)operations.publish(code,r.storeId());else operations.publish(r.pageId(),code,r.storeId());}
    @PostMapping("/{code}/unpublish") void unpublish(@PathVariable String code,@Valid @RequestBody TransitionRequest r){requireLocalAuthoring();if(r.pageId()==null)operations.unpublish(code,r.storeId());else operations.unpublish(r.pageId(),code,r.storeId());}
    @PostMapping("/{code}/archive") void archive(@PathVariable String code,@Valid @RequestBody TransitionRequest r){requireLocalAuthoring();if(r.pageId()==null)operations.archive(code,r.storeId());else operations.archive(r.pageId(),code,r.storeId());}

    private void requireLocalAuthoring() {
        if (!localAuthoringEnabled) throw BusinessException.conflict("cms.local_authoring_disabled",
            "Backoffice CMS authoring is disabled");
    }
}
