package com.fashion.commerce.admin;

import com.fashion.commerce.content.api.CmsAdminService;
import com.fashion.commerce.content.api.MenuAdminService;
import com.fashion.commerce.content.api.CmsAdminService.EditOutcome;
import com.fashion.commerce.content.api.CmsAdminService.PageInput;
import com.fashion.commerce.content.api.CmsAdminService.PageSummary;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/**
 * CMS writes, each audited in the same transaction.
 *
 * <p>Same shape as {@code MarketOperationsService}: the domain service knows
 * nothing about auditing, and the audit row commits or rolls back with the
 * change it describes.
 *
 * <p>This was missing entirely. Content had an approval gate whose whole purpose
 * is accountability — a live page may only change when a content manager says so
 * — and nothing recorded who staged an edit or who approved it. The gate without
 * the record answers "can this change happen"; it cannot answer "who put this on
 * the site", which is the question actually asked afterwards.
 *
 * <h2>Keyed on the page code, not its id</h2>
 *
 * The code and store are what a reader has when they ask "who changed the home
 * page": an id from a trail is a lookup, and an id that has since been archived
 * is a dead end. The id travels in the detail for anyone who does want it.
 *
 * <p>This mattered more before V51, when promoting a staged version changed the
 * page's id and keying on it would have split a page's history at exactly the
 * moments worth reading. The identity is stable now; the code is still the
 * better key.
 */
@Service
public class ContentOperationsService {

    private static final String ENTITY = "CMS_PAGE";

    private final CmsAdminService cms;
    private final MenuAdminService menus;
    private final StaffAudit audit;

    ContentOperationsService(CmsAdminService cms, MenuAdminService menus, StaffAudit audit) {
        this.cms = cms;
        this.menus = menus;
        this.audit = audit;
    }

    @Transactional
    public PageSummary create(String code, PageInput input, boolean external) {
        PageSummary created = cms.create(code, input, external);
        audit.record(external ? "CMS_PAGE_IMPORTED" : "CMS_PAGE_CREATED", ENTITY, code,
            detail(input, Map.of("pageId", created.id().toString(), "status", created.status())));
        return created;
    }

    /**
     * Records which of the two an edit was.
     *
     * <p>"Saved" and "staged for approval" are materially different events — one
     * is live immediately, the other is waiting for somebody — and a trail that
     * cannot tell them apart cannot answer when a change went live.
     */
    @Transactional
    public EditOutcome update(String code, PageInput input, boolean external) {
        EditOutcome outcome = cms.update(code, input, external);
        String action = outcome == EditOutcome.STAGED_FOR_APPROVAL
            ? "CMS_PAGE_STAGED" : "CMS_PAGE_EDITED";
        audit.record(external ? "CMS_PAGE_IMPORTED" : action, ENTITY, code,
            detail(input, Map.of("outcome", outcome.name())));
        return outcome;
    }

    @Transactional
    public EditOutcome update(UUID pageId, String code, PageInput input, boolean external) {
        EditOutcome outcome = cms.update(pageId, code, input, external);
        String action = outcome == EditOutcome.STAGED_FOR_APPROVAL
            ? "CMS_PAGE_STAGED" : "CMS_PAGE_EDITED";
        audit.record(external ? "CMS_PAGE_IMPORTED" : action, ENTITY, code,
            detail(input, Map.of("pageId", pageId.toString(), "outcome", outcome.name())));
        return outcome;
    }

    /**
     * The one this trail exists for: who accepted a change to a live page.
     *
     * <p>The status transition is recorded explicitly rather than left to be
     * inferred from the surrounding rows, so a reader does not have to
     * reconstruct the workflow from timestamps.
     */
    @Transactional
    public void approve(String code, UUID storeId, UUID expectedVersionId, long expectedVersion) {
        cms.approve(code, storeId, expectedVersionId, expectedVersion);
        audit.record("CMS_PAGE_APPROVED", ENTITY, code, Map.of(
            "storeId", storeId.toString(),
            "fromStatus", "PENDING_APPROVAL",
            "toStatus", "PUBLISHED"));
    }

    @Transactional
    public void approve(UUID pageId, String code, UUID storeId, UUID expectedVersionId,
                        long expectedVersion) {
        cms.approve(pageId, expectedVersionId, expectedVersion);
        audit.record("CMS_PAGE_APPROVED", ENTITY, code, Map.of(
            "pageId", pageId.toString(), "storeId", storeId.toString(),
            "fromStatus", "PENDING_APPROVAL", "toStatus", "PUBLISHED"));
    }

    @Transactional
    public void publish(String code, UUID storeId) {
        cms.publish(code, storeId);
        audit.record("CMS_PAGE_PUBLISHED", ENTITY, code, Map.of(
            "storeId", storeId.toString(), "fromStatus", "DRAFT", "toStatus", "PUBLISHED"));
    }

    @Transactional
    public void publish(UUID pageId, String code, UUID storeId) {
        cms.publish(pageId);
        audit.record("CMS_PAGE_PUBLISHED", ENTITY, code, Map.of(
            "pageId", pageId.toString(), "storeId", storeId.toString(),
            "fromStatus", "DRAFT", "toStatus", "PUBLISHED"));
    }

    @Transactional
    public void unpublish(String code, UUID storeId) {
        cms.unpublish(code, storeId);
        audit.record("CMS_PAGE_UNPUBLISHED", ENTITY, code, Map.of(
            "storeId", storeId.toString(), "fromStatus", "PUBLISHED", "toStatus", "DRAFT"));
    }

    @Transactional
    public void unpublish(UUID pageId, String code, UUID storeId) {
        cms.unpublish(pageId);
        audit.record("CMS_PAGE_UNPUBLISHED", ENTITY, code, Map.of(
            "pageId", pageId.toString(), "storeId", storeId.toString(),
            "fromStatus", "PUBLISHED", "toStatus", "DRAFT"));
    }

    @Transactional
    public void archive(String code, UUID storeId) {
        cms.archive(code, storeId);
        audit.record("CMS_PAGE_ARCHIVED", ENTITY, code, Map.of(
            "storeId", storeId.toString(), "toStatus", "ARCHIVED"));
    }

    @Transactional
    public void archive(UUID pageId, String code, UUID storeId) {
        cms.archive(pageId);
        audit.record("CMS_PAGE_ARCHIVED", ENTITY, code, Map.of(
            "pageId", pageId.toString(), "storeId", storeId.toString(),
            "toStatus", "ARCHIVED"));
    }

    // ------------------------------------------------------------ targeting

    @Transactional
    public CmsAdminService.SegmentView createSegment(CmsAdminService.SegmentInput input) {
        CmsAdminService.SegmentView created = cms.createSegment(input);
        audit.record("CMS_SEGMENT_CREATED", "CMS_SEGMENT", created.code(), Map.of(
            "storeId", String.valueOf(input.storeId()),
            "type", created.type(),
            "rule", String.valueOf(created.rule())));
        return created;
    }

    /**
     * Audited with the rule, not just the segment name.
     *
     * <p>"Who was shown this page last quarter" is answered by the rule that was
     * in force, and a line naming only the segment sends the reader to a row
     * that may since have been edited.
     */
    @Transactional
    public void target(String code, UUID storeId, String segmentCode,
                       boolean included, int priority) {
        cms.targetWorkingVersion(code, storeId, segmentCode, included, priority);
        audit.record("CMS_PAGE_TARGETED", ENTITY, code, Map.of(
            "storeId", storeId.toString(), "segment", segmentCode,
            "mode", included ? "INCLUDE" : "EXCLUDE", "priority", String.valueOf(priority)));
    }

    @Transactional
    public void target(UUID pageId, String code, UUID storeId, String segmentCode,
                       boolean included, int priority) {
        cms.targetWorkingVersion(pageId, storeId, segmentCode, included, priority);
        audit.record("CMS_PAGE_TARGETED", ENTITY, code, Map.of(
            "pageId", pageId.toString(), "storeId", storeId.toString(), "segment", segmentCode,
            "mode", included ? "INCLUDE" : "EXCLUDE", "priority", String.valueOf(priority)));
    }

    @Transactional
    public void untarget(String code, UUID storeId, String segmentCode) {
        cms.untargetWorkingVersion(code, storeId, segmentCode);
        audit.record("CMS_PAGE_UNTARGETED", ENTITY, code, Map.of(
            "storeId", storeId.toString(), "segment", segmentCode));
    }

    @Transactional
    public void untarget(UUID pageId, String code, UUID storeId, String segmentCode) {
        cms.untargetWorkingVersion(pageId, storeId, segmentCode);
        audit.record("CMS_PAGE_UNTARGETED", ENTITY, code, Map.of(
            "pageId", pageId.toString(), "storeId", storeId.toString(), "segment", segmentCode));
    }

    // ---------------------------------------------------------------- menus

    @Transactional
    public MenuAdminService.MenuView createMenu(MenuAdminService.MenuInput input) {
        MenuAdminService.MenuView created = menus.createMenu(input);
        audit.record("CMS_MENU_CREATED", "CMS_MENU", created.code(), Map.of(
            "storeId", String.valueOf(input.storeId()), "location", created.location()));
        return created;
    }

    @Transactional
    public MenuAdminService.MenuView updateMenu(UUID menuId, MenuAdminService.MenuInput input) {
        MenuAdminService.MenuView updated = menus.updateMenu(menuId, input);
        audit.record("CMS_MENU_UPDATED", "CMS_MENU", updated.code(), Map.of(
            "menuId", menuId.toString(), "location", updated.location()));
        return updated;
    }

    /**
     * Publishing a menu is what puts its links in front of shoppers, so the
     * transition is recorded the way a page's is.
     */
    @Transactional
    public MenuAdminService.MenuView changeMenuStatus(UUID menuId, String status) {
        MenuAdminService.MenuView updated = menus.changeStatus(menuId, status);
        audit.record("CMS_MENU_STATUS_CHANGED", "CMS_MENU", updated.code(), Map.of(
            "menuId", menuId.toString(), "toStatus", updated.status()));
        return updated;
    }

    @Transactional
    public MenuAdminService.ItemView saveMenuItem(UUID menuId, MenuAdminService.ItemInput input) {
        MenuAdminService.ItemView saved = menus.saveItem(menuId, input);
        audit.record(input.id() == null ? "CMS_MENU_ITEM_ADDED" : "CMS_MENU_ITEM_UPDATED",
            "CMS_MENU", menuId.toString(), Map.of(
                "itemId", saved.id().toString(), "linkType", saved.linkType(),
                "target", String.valueOf(saved.target())));
        return saved;
    }

    @Transactional
    public void deleteMenuItem(UUID menuId, UUID itemId) {
        menus.deleteItem(menuId, itemId);
        audit.record("CMS_MENU_ITEM_REMOVED", "CMS_MENU", menuId.toString(),
            Map.of("itemId", itemId.toString()));
    }

    /**
     * The scope a write applied to, alongside whatever the caller adds.
     *
     * <p>Scope is recorded on every line because the same code means different
     * pages in different markets: without it, "who changed home" has as many
     * answers as the store has markets.
     */
    private static Map<String, String> detail(PageInput input, Map<String, String> extra) {
        Map<String, String> detail = new java.util.LinkedHashMap<>(extra);
        detail.put("storeId", String.valueOf(input.storeId()));
        detail.put("websiteId", String.valueOf(input.websiteId()));
        detail.put("websiteMarketId", String.valueOf(input.websiteMarketId()));
        detail.put("locale", String.valueOf(input.locale()));
        return Map.copyOf(detail);
    }
}
