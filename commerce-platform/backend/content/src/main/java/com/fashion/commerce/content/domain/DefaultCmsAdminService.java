package com.fashion.commerce.content.domain;

import com.fashion.commerce.content.api.CmsAdminService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Authoring over a page and its versions.
 *
 * <pre>
 *   cms_page           the page            stable id, one per scope + code
 *   cms_page_version   what it looks like  one online, one being worked on,
 *                                          any number archived
 * </pre>
 *
 * <p>A live page is never edited. An edit either rewrites the working version or
 * creates one beside the published one; approval promotes it and archives what
 * it replaced. The page's own row is untouched throughout, which is what lets a
 * menu item or a navigation node reference a page by id and still be pointing at
 * it after somebody approves a change.
 */
@Service
class DefaultCmsAdminService implements CmsAdminService {

    private static final Pattern CODE = Pattern.compile("[a-z0-9][a-z0-9-]{0,119}");

    /** The statuses that mean "being worked on" — at most one exists per page. */
    private static final List<String> WORKING = List.of("DRAFT", "PENDING_APPROVAL");

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    DefaultCmsAdminService(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private record Version(UUID id, String status, long rowVersion) {}

    // ------------------------------------------------------------------ read

    /**
     * One row per page, not per translation.
     *
     * <p>This used to join translations without a locale filter, so a page
     * authored in three languages appeared three times in the back office.
     */
    @Override @Transactional(readOnly = true)
    public List<PageSummary> list() {
        return jdbc.query("""
            SELECT p.id, p.code, p.page_type, p.source, p.store_id, s.code AS store_code,
                   v.status, v.updated_at, t.title
              FROM cms_page p
              JOIN store s ON s.id = p.store_id
              LEFT JOIN LATERAL (
                  SELECT ver.id, ver.status, ver.updated_at FROM cms_page_version ver
                   WHERE ver.page_id = p.id AND ver.status <> 'ARCHIVED'
                   -- The version being worked on outranks the live one here: it
                   -- is the one an operator came to look at.
                   ORDER BY (ver.status IN ('DRAFT','PENDING_APPROVAL')) DESC,
                            ver.version_number DESC
                   LIMIT 1
              ) v ON TRUE
              LEFT JOIN LATERAL (
                  SELECT tr.title FROM cms_page_translation tr
                   WHERE tr.page_version_id = v.id
                   ORDER BY (tr.locale = s.default_locale) DESC, tr.locale LIMIT 1
              ) t ON TRUE
             ORDER BY v.updated_at DESC NULLS LAST
            """, this::summary);
    }

    @Override @Transactional(readOnly = true)
    public Optional<PageDetail> find(String code, UUID storeId) {
        List<PageDetail> pages = findWhere("p.code = ? AND p.store_id = ?", code, storeId);
        if (pages.size() > 1) {
            throw BusinessException.conflict("cms.page_scope_required",
                "More than one scoped page uses this code; address it by page id");
        }
        return pages.stream().findFirst();
    }

    @Override @Transactional(readOnly = true)
    public Optional<PageDetail> find(UUID pageId) {
        return findWhere("p.id = ?", pageId).stream().findFirst();
    }

    private List<PageDetail> findWhere(String predicate, Object... args) {
        return jdbc.query("""
            SELECT p.id, p.code, p.page_type, p.source, p.store_id, s.code AS store_code,
                   p.external_provider, p.external_id,
                   v.id AS version_id, v.status, v.effective_from, v.effective_to,
                   COALESCE(v.row_version, 0) AS row_version, t.locale, t.title
              FROM cms_page p
              JOIN store s ON s.id = p.store_id
              LEFT JOIN LATERAL (
                  SELECT ver.id, ver.status, ver.effective_from, ver.effective_to, ver.row_version
                    FROM cms_page_version ver
                   WHERE ver.page_id = p.id AND ver.status <> 'ARCHIVED'
                   ORDER BY (ver.status IN ('DRAFT','PENDING_APPROVAL')) DESC,
                            ver.version_number DESC
                   LIMIT 1
              ) v ON TRUE
              LEFT JOIN LATERAL (
                  SELECT tr.locale, tr.title FROM cms_page_translation tr
                   WHERE tr.page_version_id = v.id
                   ORDER BY (tr.locale = s.default_locale) DESC, tr.locale LIMIT 1
              ) t ON TRUE
             WHERE %s
            """.formatted(predicate),
            (rs, n) -> new PageDetail(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("title"), rs.getString("locale"), rs.getString("status"),
                rs.getString("page_type"), rs.getString("source"),
                rs.getObject("store_id", UUID.class), rs.getString("store_code"),
                instant(rs, "effective_from"), instant(rs, "effective_to"),
                rs.getString("external_provider"), rs.getString("external_id"),
                componentsOf(rs.getObject("version_id", UUID.class), rs.getString("locale")),
                rs.getObject("version_id", UUID.class), rs.getLong("row_version")),
            args);
    }

    private List<ComponentInput> componentsOf(UUID versionId, String locale) {
        if (versionId == null) return List.of();
        return jdbc.query("""
            SELECT c.id, c.component_type, c.name, psc.slot_code, psc.position, ct.content
              FROM page_slot_component psc
              JOIN cms_component c ON c.id = psc.component_id
              LEFT JOIN cms_component_translation ct
                     ON ct.component_id = c.id AND ct.locale = ?
             WHERE psc.page_version_id = ? ORDER BY psc.slot_code, psc.position
            """,
            (rs, n) -> new ComponentInput(rs.getObject("id", UUID.class).toString(),
                rs.getString("component_type"), rs.getString("name"), rs.getString("slot_code"),
                rs.getInt("position"), readMap(rs.getString("content"))), locale, versionId);
    }

    // ----------------------------------------------------------------- write

    @Override @Transactional
    public PageSummary create(String code, PageInput input, boolean external) {
        validate(code, input);
        UUID template = requireTemplate(input.templateCode());
        UUID pageId;
        try {
            pageId = jdbc.queryForObject("""
                INSERT INTO cms_page(store_id,website_id,website_market_id,template_id,code,
                                     page_type,source,external_provider,external_id)
                VALUES(?,?,?,?,?,?,?,?,?) RETURNING id
                """, UUID.class, input.storeId(), input.websiteId(), input.websiteMarketId(),
                template, code, input.pageType(),
                external ? "EXTERNAL" : "LOCAL", input.externalProvider(), input.externalId());
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw BusinessException.conflict("cms.page_exists",
                "A page with this code already exists for the store");
        }
        newVersion(pageId, input, "DRAFT");
        return find(pageId)
            .map(p -> new PageSummary(p.id(), p.code(), p.title(), p.status(), p.pageType(),
                p.source(), p.storeId(), p.storeCode(), Instant.now()))
            .orElseThrow();
    }

    /**
     * Edits go to a working version; the published one keeps serving.
     *
     * <p>This used to set the serving row to DRAFT, so an editor fixing a typo
     * took the page off the storefront until somebody remembered to publish it
     * again — and nothing said so.
     */
    @Override @Transactional
    public EditOutcome update(String code, PageInput input, boolean external) {
        validate(code, input);
        return update(requirePage(code, input), code, input, external);
    }

    @Override @Transactional
    public EditOutcome update(UUID pageId, String code, PageInput input, boolean external) {
        validate(code, input);
        requirePage(pageId, input.storeId());
        Long matches = jdbc.queryForObject("SELECT count(*) FROM cms_page WHERE id=? AND code=?",
            Long.class, pageId, code);
        if (matches == null || matches == 0) throw BusinessException.notFound("CMS page", code);

        jdbc.update("""
            UPDATE cms_page SET page_type=?, source=?, external_provider=?, external_id=?,
              updated_at=now(), row_version=row_version+1 WHERE id=?
            """, input.pageType(), external ? "EXTERNAL" : "LOCAL",
            input.externalProvider(), input.externalId(), pageId);

        Optional<Version> working = version(pageId, WORKING);
        if (working.isPresent()) {
            // Two authors on one working version was last-write-wins: the second
            // save deleted the first's components and replaced them, with nothing
            // told to either of them.
            requireVersion(working.get(), input.expectedVersionId(), input.expectedVersion());
            rewrite(working.get().id(), input);
            return "PENDING_APPROVAL".equals(working.get().status())
                ? EditOutcome.STAGED_FOR_APPROVAL : EditOutcome.EDITED_WORKING_COPY;
        }
        // No working version, so what is being edited is the live one: stage a
        // copy beside it and leave the live one exactly as it is.
        Version online = version(pageId, List.of("PUBLISHED"))
            .orElseThrow(() -> BusinessException.notFound("CMS page", code));
        // Checked against the live version the author was shown. Two authors
        // both editing a live page would otherwise each think they had staged
        // their change, and the unique index would refuse the second with a
        // constraint violation rather than an explanation.
        requireVersion(online, input.expectedVersionId(), input.expectedVersion());
        newVersion(pageId, input, "PENDING_APPROVAL");
        return EditOutcome.STAGED_FOR_APPROVAL;
    }

    /**
     * Puts the staged version online, in one transaction.
     *
     * <p>The version it replaces is archived rather than deleted — what was
     * serving yesterday is what an audit asks about — and the swap happens
     * together, so the storefront never sees a moment with no published version.
     */
    @Override @Transactional
    public void approve(String code, UUID storeId, UUID expectedVersionId, long expectedVersion) {
        approve(requirePage(code, storeId), expectedVersionId, expectedVersion);
    }

    @Override @Transactional
    public void approve(UUID pageId, UUID expectedVersionId, long expectedVersion) {
        Version staged = version(pageId, List.of("PENDING_APPROVAL"))
            .orElseThrow(() -> BusinessException.unprocessable("cms.nothing_staged",
                "There is no staged version of this page awaiting approval"));
        // The version the approver actually read. An author can rewrite a staged
        // version at any moment, and approving one that changed in between puts
        // content live that nobody reviewed — which is the failure the approval
        // gate exists to prevent, arriving through the gate itself.
        requireVersion(staged, expectedVersionId, expectedVersion);

        // Archived first: one PUBLISHED version per page is a partial unique
        // index, so promoting before retiring the old one collides.
        jdbc.update("""
            UPDATE cms_page_version SET status='ARCHIVED', updated_at=now()
             WHERE page_id=? AND status='PUBLISHED'
            """, pageId);
        jdbc.update("""
            UPDATE cms_page_version SET status='PUBLISHED', published_at=now(), updated_at=now(),
              row_version=row_version+1 WHERE id=?
            """, staged.id());
        componentStatus(staged.id(), "PUBLISHED");
    }

    /**
     * First publication, for a page that has never been online.
     *
     * <p>Refuses a staged edit: that is {@link #approve}'s decision, and letting
     * publish do it would route a change to a live page around the approval it
     * is supposed to need.
     */
    @Override @Transactional
    public void publish(String code, UUID storeId) {
        publish(requirePage(code, storeId));
    }

    @Override @Transactional
    public void publish(UUID pageId) {
        if (version(pageId, List.of("PENDING_APPROVAL")).isPresent()) {
            throw BusinessException.unprocessable("cms.approval_required",
                "This edit is staged against a live page and needs approval, not publishing");
        }
        Version draft = version(pageId, List.of("DRAFT"))
            .orElseThrow(() -> BusinessException.notFound("CMS page", pageId.toString()));
        jdbc.update("""
            UPDATE cms_page_version SET status='PUBLISHED', published_at=now(), updated_at=now()
             WHERE id=?
            """, draft.id());
        componentStatus(draft.id(), "PUBLISHED");
    }

    /** Takes the online version down; any staged edit is left alone. */
    @Override @Transactional
    public void unpublish(String code, UUID storeId) {
        unpublish(requirePage(code, storeId));
    }

    @Override @Transactional
    public void unpublish(UUID pageId) {
        Version online = version(pageId, List.of("PUBLISHED"))
            .orElseThrow(() -> BusinessException.notFound("CMS page", pageId.toString()));
        jdbc.update("UPDATE cms_page_version SET status='DRAFT', updated_at=now() WHERE id=?",
            online.id());
        componentStatus(online.id(), "DRAFT");
    }

    @Override @Transactional
    public void archive(String code, UUID storeId) {
        archive(requirePage(code, storeId));
    }

    @Override @Transactional
    public void archive(UUID pageId) {
        int n = jdbc.update("""
            UPDATE cms_page_version SET status='ARCHIVED', updated_at=now()
             WHERE page_id=? AND status <> 'ARCHIVED'
            """, pageId);
        if (n == 0) throw BusinessException.notFound("CMS page", pageId.toString());
    }

    // ------------------------------------------------------------- templates

    @Override @Transactional(readOnly = true)
    public List<TemplateView> templates() {
        return jdbc.query("SELECT id, code, name FROM page_template ORDER BY code",
            (rs, n) -> {
                UUID id = rs.getObject("id", UUID.class);
                return new TemplateView(id, rs.getString("code"), rs.getString("name"), slotsOf(id));
            });
    }

    private List<SlotView> slotsOf(UUID templateId) {
        return jdbc.query("""
            SELECT slot_code, position, allowed_component_types
              FROM template_slot WHERE template_id = ? ORDER BY position, slot_code
            """,
            (rs, n) -> {
                java.sql.Array allowed = rs.getArray("allowed_component_types");
                return new SlotView(rs.getString("slot_code"), rs.getInt("position"),
                    allowed == null ? null : List.of((String[]) allowed.getArray()));
            }, templateId);
    }

    /**
     * The template a page is authored against.
     *
     * <p>Defaults to {@code content-page} rather than to whichever row came back
     * first, which is what the writer used to do — every page in the system is on
     * that template because nothing ever offered another.
     */
    private UUID requireTemplate(String code) {
        String wanted = blank(code) ? "content-page" : code.trim();
        List<UUID> ids = jdbc.queryForList(
            "SELECT id FROM page_template WHERE code = ?", UUID.class, wanted);
        if (ids.isEmpty()) {
            throw BusinessException.badRequest("cms.unknown_template",
                "'" + wanted + "' is not a page template");
        }
        return ids.get(0);
    }

    /**
     * Where a component may go, and what may go there.
     *
     * <p>Unvalidated, a slot name is free text that renders nothing when it is
     * wrong: the component saves, the page looks empty, and the author has no way
     * to tell why. {@code allowed_component_types} is the same rule one level
     * down — a footer band that only takes banners should say so at save time
     * rather than silently at render time.
     *
     * @return the slot to file this component under
     */
    private String requireSlot(ComponentInput component, List<SlotView> slots) {
        if (slots.isEmpty()) {
            throw BusinessException.unprocessable("cms.template_has_no_slots",
                "This page's template defines no slots to place components in");
        }
        // No slot named: the template's first, which is what an editor means by
        // "the body" — not a hard-coded literal that may not exist on it.
        String slot = blank(component.slot()) ? slots.get(0).slotCode() : component.slot().trim();

        SlotView target = slots.stream().filter(s -> s.slotCode().equals(slot)).findFirst()
            .orElseThrow(() -> BusinessException.unprocessable("cms.unknown_slot",
                "'" + slot + "' is not a slot on this template. Available: "
                    + slots.stream().map(SlotView::slotCode).toList()));

        List<String> allowed = target.allowedComponentTypes();
        if (allowed != null && !allowed.contains(component.type())) {
            throw BusinessException.unprocessable("cms.component_not_allowed",
                "Slot '" + slot + "' accepts " + allowed + ", not '" + component.type() + "'");
        }
        return slot;
    }

    // ------------------------------------------------------------- targeting

    @Override @Transactional(readOnly = true)
    public List<SegmentView> segments(UUID storeId) {
        return jdbc.query("""
            SELECT id, code, name, description, type, rule_json, status
              FROM cms_segment WHERE store_id = ? ORDER BY code
            """,
            (rs, n) -> new SegmentView(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("name"), rs.getString("description"), rs.getString("type"),
                readMap(rs.getString("rule_json")), rs.getString("status")),
            storeId);
    }

    @Override @Transactional
    public SegmentView createSegment(SegmentInput input) {
        if (input == null || input.storeId() == null) {
            throw BusinessException.badRequest("cms.store_required", "A store is required");
        }
        required(input.code(), "segment code");
        required(input.name(), "segment name");
        String type = required(input.type(), "segment type").toUpperCase(java.util.Locale.ROOT);
        if (!List.of("LOCATION", "CUSTOMER", "DEVICE").contains(type)) {
            throw BusinessException.badRequest("cms.unknown_segment_type",
                "'" + type + "' is not a segment type");
        }
        // A LOCATION segment with no countries matches nobody, which is a rule an
        // author almost certainly did not mean to write.
        if ("LOCATION".equals(type)
                && !(input.rule() != null && input.rule().get("countries") instanceof List<?> c
                     && !c.isEmpty())) {
            throw BusinessException.badRequest("cms.segment_rule_required",
                "A LOCATION segment needs at least one country, e.g. {\"countries\":[\"AE\"]}");
        }
        try {
            UUID id = jdbc.queryForObject("""
                INSERT INTO cms_segment(store_id, code, name, description, type, rule_json)
                VALUES(?,?,?,?,?,?::jsonb) RETURNING id
                """, UUID.class, input.storeId(), input.code().trim(), input.name(),
                input.description(), type, writeJson(input.rule()));
            return segments(input.storeId()).stream()
                .filter(s -> s.id().equals(id)).findFirst().orElseThrow();
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw BusinessException.conflict("cms.segment_exists",
                "A segment with this code already exists for the store");
        }
    }

    @Override @Transactional
    public void targetWorkingVersion(String code, UUID storeId, String segmentCode,
                                     boolean included, int priority) {
        targetWorkingVersion(requirePage(code, storeId), storeId, segmentCode, included, priority);
    }

    @Override @Transactional
    public void targetWorkingVersion(UUID pageId, UUID storeId, String segmentCode,
                                     boolean included, int priority) {
        UUID versionId = requireWorkingVersion(requirePage(pageId, storeId));
        UUID segmentId = requireSegment(storeId, segmentCode);
        jdbc.update("""
            INSERT INTO cms_page_target(page_version_id, segment_id, is_included, priority)
            VALUES(?,?,?,?)
            ON CONFLICT (page_version_id, segment_id)
            DO UPDATE SET is_included = excluded.is_included, priority = excluded.priority,
                          status = 'ACTIVE'
            """, versionId, segmentId, included, priority);
    }

    @Override @Transactional
    public void untargetWorkingVersion(String code, UUID storeId, String segmentCode) {
        untargetWorkingVersion(requirePage(code, storeId), storeId, segmentCode);
    }

    @Override @Transactional
    public void untargetWorkingVersion(UUID pageId, UUID storeId, String segmentCode) {
        UUID versionId = requireWorkingVersion(requirePage(pageId, storeId));
        jdbc.update("DELETE FROM cms_page_target WHERE page_version_id = ? AND segment_id = ?",
            versionId, requireSegment(storeId, segmentCode));
    }

    /**
     * The version an author may change.
     *
     * <p>Never the published one: retargeting a live page is a change to who
     * sees it, which is exactly the kind of change the approval gate exists for.
     */
    private UUID requireWorkingVersion(String code, UUID storeId) {
        return requireWorkingVersion(requirePage(code, storeId));
    }

    private UUID requireWorkingVersion(UUID pageId) {
        return version(pageId, WORKING)
            .orElseThrow(() -> BusinessException.unprocessable("cms.no_working_version",
                "Edit this page first: targeting changes go through the same approval as content"))
            .id();
    }

    /**
     * @throws BusinessException 409 when the version moved under the caller.
     *
     * <p>Matches the platform's convention everywhere else: the client sends the
     * {@code rowVersion} it was shown, the service compares, and a mismatch is a
     * conflict the operator resolves by reloading — never a silent overwrite.
     */
    private static void requireVersion(Version version, UUID expectedId, long expectedVersion) {
        // A null id is a caller with nothing to conflict with — create.
        if (expectedId == null) return;
        if (!version.id().equals(expectedId) || version.rowVersion() != expectedVersion) {
            throw BusinessException.conflict("cms.version_conflict",
                "This page was changed by someone else — reload and reapply your changes");
        }
    }

    private UUID requireSegment(UUID storeId, String segmentCode) {
        List<UUID> ids = jdbc.queryForList(
            "SELECT id FROM cms_segment WHERE store_id = ? AND code = ?",
            UUID.class, storeId, segmentCode);
        if (ids.isEmpty()) throw BusinessException.notFound("Segment", segmentCode);
        return ids.get(0);
    }

    // --------------------------------------------------------------- helpers

    private Optional<Version> version(UUID pageId, List<String> statuses) {
        String inList = statuses.stream().map(s -> "?")
            .collect(java.util.stream.Collectors.joining(","));
        Object[] args = new Object[statuses.size() + 1];
        args[0] = pageId;
        for (int i = 0; i < statuses.size(); i++) args[i + 1] = statuses.get(i);

        List<Version> found = jdbc.query("""
            SELECT id, status, row_version FROM cms_page_version
             WHERE page_id = ? AND status IN (%s)
             ORDER BY version_number DESC LIMIT 1
            """.formatted(inList),
            (rs, n) -> new Version(rs.getObject("id", UUID.class), rs.getString("status"),
                rs.getLong("row_version")), args);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    /**
     * The page within its own scope, nulls included.
     *
     * <p>{@code IS NOT DISTINCT FROM} is what keeps a null scope from matching
     * everything: a global page and a market-scoped page of the same code are
     * different pages.
     */
    private UUID requirePage(String code, PageInput input) {
        List<UUID> ids = jdbc.queryForList("""
            SELECT id FROM cms_page
             WHERE code = ? AND store_id = ?
               AND website_id IS NOT DISTINCT FROM ?
               AND website_market_id IS NOT DISTINCT FROM ?
            """, UUID.class, code, input.storeId(), input.websiteId(), input.websiteMarketId());
        if (ids.isEmpty()) throw BusinessException.notFound("CMS page", code);
        return ids.get(0);
    }

    private UUID requirePage(String code, UUID storeId) {
        List<UUID> ids = jdbc.queryForList(
            "SELECT id FROM cms_page WHERE code = ? AND store_id = ?",
            UUID.class, code, storeId);
        if (ids.isEmpty()) throw BusinessException.notFound("CMS page", code);
        if (ids.size() > 1) {
            throw BusinessException.conflict("cms.page_scope_required",
                "More than one scoped page uses this code; address it by page id");
        }
        return ids.get(0);
    }

    private UUID requirePage(UUID pageId, UUID storeId) {
        List<UUID> ids = jdbc.queryForList(
            "SELECT id FROM cms_page WHERE id = ? AND store_id = ?", UUID.class, pageId, storeId);
        if (ids.isEmpty()) throw BusinessException.notFound("CMS page", pageId.toString());
        return ids.get(0);
    }

    /** A new version at the end of the page's history. */
    private UUID newVersion(UUID pageId, PageInput input, String status) {
        UUID versionId = jdbc.queryForObject("""
            INSERT INTO cms_page_version(page_id, version_number, status, effective_from, effective_to)
            VALUES (?, COALESCE((SELECT max(version_number) FROM cms_page_version WHERE page_id=?),0)+1,
                    ?, ?, ?) RETURNING id
            """, UUID.class, pageId, pageId, status, ts(input.validFrom()), ts(input.validTo()));
        writeContent(versionId, input, status);
        return versionId;
    }

    private void rewrite(UUID versionId, PageInput input) {
        String status = jdbc.queryForObject(
            "SELECT status FROM cms_page_version WHERE id=?", String.class, versionId);
        jdbc.update("""
            UPDATE cms_page_version SET effective_from=?, effective_to=?, updated_at=now(),
              row_version=row_version+1 WHERE id=?
            """, ts(input.validFrom()), ts(input.validTo()), versionId);
        jdbc.update("DELETE FROM cms_component WHERE id IN "
            + "(SELECT component_id FROM page_slot_component WHERE page_version_id=?)", versionId);
        writeContent(versionId, input, status);
    }

    /**
     * Components are written at their version's own status.
     *
     * <p>A staged version's components must not be PUBLISHED: the delivery query
     * requires {@code c.status='PUBLISHED'}, so publishing them would let an
     * unapproved edit reach the storefront through the component join while its
     * version is still waiting.
     */
    private void writeContent(UUID versionId, PageInput input, String status) {
        UUID templateId = jdbc.queryForObject("""
            SELECT p.template_id FROM cms_page p
              JOIN cms_page_version v ON v.page_id = p.id WHERE v.id = ?
            """, UUID.class, versionId);
        List<SlotView> slots = slotsOf(templateId);

        jdbc.update("""
            INSERT INTO cms_page_translation(page_version_id, locale, title)
            VALUES(?,?,?) ON CONFLICT(page_version_id, locale) DO UPDATE SET title=excluded.title
            """, versionId, input.locale(), input.title());

        String componentStatus = "PUBLISHED".equals(status) ? "PUBLISHED" : "DRAFT";
        int fallback = 0;
        List<ComponentInput> components =
            input.components() == null ? List.of() : input.components();
        for (ComponentInput c : components) {
            UUID componentId = UUID.randomUUID();
            jdbc.update("""
                INSERT INTO cms_component(id,store_id,component_type,name,status,config)
                VALUES(?,?,?,?,?,'{}')
                """, componentId, input.storeId(), required(c.type(), "component type"),
                required(c.name(), "component name"), componentStatus);
            jdbc.update("""
                INSERT INTO cms_component_translation(component_id,locale,content)
                VALUES(?,?,?::jsonb)
                """, componentId, input.locale(), writeJson(c.fields()));
            jdbc.update("""
                INSERT INTO page_slot_component(page_version_id,slot_code,component_id,position)
                VALUES(?,?,?,?)
                """, versionId, requireSlot(c, slots), componentId,
                c.position() < 0 ? fallback : c.position());
            fallback++;
        }
    }

    private void componentStatus(UUID versionId, String status) {
        jdbc.update("""
            UPDATE cms_component SET status=?, updated_at=now()
             WHERE id IN (SELECT component_id FROM page_slot_component WHERE page_version_id=?)
            """, status, versionId);
    }

    private void validate(String code, PageInput in) {
        if (code == null || !CODE.matcher(code).matches()) {
            throw BusinessException.badRequest("cms.invalid_code",
                "Use lowercase letters, numbers and hyphens for the page code");
        }
        if (in == null || in.storeId() == null) {
            throw BusinessException.badRequest("cms.store_required", "A store is required");
        }
        required(in.title(), "title");
        required(in.locale(), "locale");
        required(in.pageType(), "page type");
        if (in.validFrom() != null && in.validTo() != null && !in.validTo().isAfter(in.validFrom())) {
            throw BusinessException.badRequest("cms.invalid_schedule",
                "Valid-to must be after valid-from");
        }
    }

    private PageSummary summary(ResultSet r, int n) throws SQLException {
        return new PageSummary(r.getObject("id", UUID.class), r.getString("code"),
            r.getString("title"), r.getString("status"), r.getString("page_type"),
            r.getString("source"), r.getObject("store_id", UUID.class),
            r.getString("store_code"), instant(r, "updated_at"));
    }

    private static Instant instant(ResultSet r, String c) throws SQLException {
        Timestamp t = r.getTimestamp(c);
        return t == null ? null : t.toInstant();
    }
    private static Timestamp ts(Instant i) { return i == null ? null : Timestamp.from(i); }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
    private static String required(String s, String label) {
        if (blank(s)) throw BusinessException.badRequest("cms.field_required", label + " is required");
        return s.trim();
    }
    private String writeJson(Map<String, Object> value) {
        try { return json.writeValueAsString(value == null ? Map.of() : value); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException(e); }
    }
    private Map<String, Object> readMap(String value) {
        try { return value == null ? Map.of() : json.readValue(value, new TypeReference<>() {}); }
        catch (JsonProcessingException e) { throw new IllegalStateException(e); }
    }
}
