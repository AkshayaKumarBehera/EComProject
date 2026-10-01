package com.fashion.commerce.content.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Authoring contract shared by the back office and external CMS imports. */
public interface CmsAdminService {
    record ComponentInput(String id, String type, String name, String slot, int position,
                          Map<String, Object> fields) {}
    /**
     * @param websiteId narrows this page to one site; null means every site of
     *        the store
     * @param websiteMarketId narrows it further to one market; null means every
     *        market of the site. A global page stays one row — a market that
     *        needs something different adds a row that outranks it, rather than
     *        every page being duplicated into every market.
     */
    /** One slot a template offers, and what it will accept. Null allows anything. */
    record SlotView(String slotCode, int position, List<String> allowedComponentTypes) {}

    /** A template and its slots, for an editor to lay a page out against. */
    record TemplateView(UUID id, String code, String name, List<SlotView> slots) {}

    List<TemplateView> templates();

    // ------------------------------------------------------------- targeting

    /**
     * A reusable audience.
     *
     * @param type only {@code LOCATION} is evaluated at delivery today. A
     *        {@code CUSTOMER} or {@code DEVICE} segment can be created and
     *        attached, and a version targeted at one will simply not be served —
     *        serving it to everyone would leak the campaign it was narrowed to.
     * @param rule the rule in its type's shape; {@code {"countries":["AE"]}} for
     *        LOCATION.
     */
    record SegmentInput(UUID storeId, String code, String name, String description,
                        String type, Map<String, Object> rule) {}

    record SegmentView(UUID id, String code, String name, String description, String type,
                       Map<String, Object> rule, String status) {}

    List<SegmentView> segments(UUID storeId);

    SegmentView createSegment(SegmentInput input);

    /**
     * Points a page's working version at a segment.
     *
     * <p>Attached to the version rather than the page, so a change to who a page
     * is for is staged and approved with the content it belongs to instead of
     * going live on its own.
     *
     * @param included false to exclude — an exclusion beats every inclusion,
     *        because "everyone in India except Kerala" is the rule people write.
     */
    void targetWorkingVersion(String code, UUID storeId, String segmentCode,
                              boolean included, int priority);

    /** Removes a segment from a page's working version. */
    void untargetWorkingVersion(String code, UUID storeId, String segmentCode);

    /**
     * @param expectedVersionId the version the author was editing, and
     *        {@code expectedVersion} its {@code rowVersion}. Both, because
     *        row_version restarts at zero on every new version: a token holding
     *        only the number matches a <em>different</em> version that happens to
     *        be at the same number, which is the common case — a freshly staged
     *        version is at zero and so is the published one it was staged from.
     *        Null id skips the check, which is what create does.
     */
    record PageInput(UUID storeId, UUID websiteId, UUID websiteMarketId, String templateCode,
                     String title, String locale, String pageType,
                     Instant validFrom, Instant validTo, List<ComponentInput> components,
                     String externalProvider, String externalId,
                     UUID expectedVersionId, long expectedVersion) {}
    record PageSummary(UUID id, String code, String title, String status, String pageType,
                       String source, UUID storeId, String storeCode, Instant updatedAt) {}
    record PageDetail(UUID id, String code, String title, String locale, String status,
                      String pageType, String source, UUID storeId, String storeCode,
                      Instant validFrom, Instant validTo, String externalProvider,
                      String externalId, List<ComponentInput> components,
                      /* The version being shown, and its rowVersion — send both back. */
                      UUID versionId, long rowVersion) {}

    List<PageSummary> list();
    Optional<PageDetail> find(UUID pageId);
    Optional<PageDetail> find(String code, UUID storeId);
    PageSummary create(String code, PageInput input, boolean external);
    /**
     * Edits a page without disturbing the version that is online.
     *
     * <p>A page that is live gets a <em>staged</em> copy; the online one keeps
     * serving until {@link #approve} promotes the edit. A page that has never
     * been online is simply rewritten.
     */
    EditOutcome update(String code, PageInput input, boolean external);
    EditOutcome update(UUID pageId, String code, PageInput input, boolean external);

    /**
     * What an edit actually did, so the caller can say so.
     *
     * <p>The two are materially different to an author — one change is live the
     * moment it is saved, the other is waiting for somebody — and an audit line
     * that cannot tell them apart cannot answer "when did this go live".
     */
    enum EditOutcome {
        /** A page that has never been online was rewritten in place. */
        EDITED_WORKING_COPY,
        /** A live page was left serving and the change staged for approval. */
        STAGED_FOR_APPROVAL
    }

    /**
     * Puts the staged version online and archives the one it replaces.
     *
     * <p>Separate from {@link #publish} because it is a different decision made
     * by a different person: publishing is an author releasing a page that has
     * never been live, approving is a content manager accepting a change to one
     * that is.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 422 when
     *         nothing is staged
     */
    /**
     * @param expectedVersion the staged version the approver reviewed. An author
     *        can rewrite a staged version at any moment, and approving one that
     *        was rewritten in between puts content live that nobody read.
     */
    void approve(String code, UUID storeId, UUID expectedVersionId, long expectedVersion);
    void approve(UUID pageId, UUID expectedVersionId, long expectedVersion);

    /** First publication of a page that has never been online. */
    void publish(String code, UUID storeId);
    void publish(UUID pageId);
    void unpublish(String code, UUID storeId);
    void unpublish(UUID pageId);
    void archive(String code, UUID storeId);
    void archive(UUID pageId);

    void targetWorkingVersion(UUID pageId, UUID storeId, String segmentCode,
                              boolean included, int priority);
    void untargetWorkingVersion(UUID pageId, UUID storeId, String segmentCode);
}
