package com.fashion.commerce.content.domain;

import com.fashion.commerce.content.api.ContentDirectory;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Delivers the same component contract as the external CMS, from local pages.
 *
 * <p>Reads the <em>published version</em> of a page. A staged edit is a
 * different version row and is invisible here however far along it is, which is
 * what lets an editor work on a live page without the storefront seeing it.
 *
 * <h2>Scope precedence</h2>
 *
 * <pre>
 *   WebsiteMarket + locale     this market's own page
 *   Website + locale           this site's page
 *   Store + locale             the global page
 * </pre>
 *
 * <p>Most specific wins, and the fallback is what makes the model usable: a
 * global page is one row, and a market that needs something different adds one
 * row that outranks it. Without the fallback every page would have to be
 * duplicated into every market to express a difference that usually does not
 * exist.
 */
class LocalCmsContentDirectory implements ContentDirectory {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    LocalCmsContentDirectory(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private record Row(UUID versionId, String title) {}

    @Override
    public ContentPage page(String slug, ContentScope scope) {
        List<Row> rows = jdbc.query("""
            SELECT v.id AS version_id, t.title
              FROM cms_page p
              JOIN store s ON s.id = p.store_id
              JOIN cms_page_version v ON v.page_id = p.id AND v.status = 'PUBLISHED'
              -- The requested language, then the store's own, then whatever
              -- exists. A plain join on the requested locale returned a row with
              -- a null title and components whose fields were all empty, so a
              -- page published only in en-IN answered a hi-IN shopper with
              -- `published: true` and a blank page.
              LEFT JOIN LATERAL (
                  SELECT tr.title FROM cms_page_translation tr
                   WHERE tr.page_version_id = v.id
                   ORDER BY (tr.locale = ?) DESC, (tr.locale = s.default_locale) DESC, tr.locale
                   LIMIT 1
              ) t ON TRUE
              -- Who this version is for. A segment the platform cannot evaluate
              -- never matches: serving a version targeted at "VIP customers" to
              -- everyone leaks the campaign, while not serving it only means
              -- those shoppers see the untargeted page.
              LEFT JOIN LATERAL (
                  SELECT count(*) FILTER (WHERE tg.status = 'ACTIVE') AS targets,
                         count(*) FILTER (WHERE tg.status = 'ACTIVE'
                                           AND tg.is_included)        AS inclusions,
                         bool_or(tg.is_included AND m.matched)        AS included,
                         bool_or(NOT tg.is_included AND m.matched)    AS excluded,
                         max(tg.priority) FILTER (WHERE m.matched)    AS priority
                    FROM cms_page_target tg
                    LEFT JOIN cms_segment sg ON sg.id = tg.segment_id
                    CROSS JOIN LATERAL (
                        -- jsonb_exists, not the ? operator: JDBC counts a bare
                        -- ? as a bind placeholder, so the operator form makes the
                        -- driver demand a parameter that does not exist.
                        SELECT tg.status = 'ACTIVE'
                               AND sg.status = 'ACTIVE'
                               AND (tg.start_date IS NULL OR tg.start_date <= now())
                               AND (tg.end_date IS NULL OR tg.end_date > now())
                               AND sg.type = 'LOCATION'
                               AND jsonb_exists(sg.rule_json -> 'countries',
                                                COALESCE(?, '')) AS matched
                    ) m
                   WHERE tg.page_version_id = v.id
              ) tgt ON TRUE
             WHERE p.code = ? AND s.code = ?
               AND (v.effective_from IS NULL OR v.effective_from <= now())
               AND (v.effective_to   IS NULL OR v.effective_to   >  now())
               -- Untargeted serves everyone; targeted needs a match and no
               -- exclusion. An exclusion beats every inclusion.
               AND (COALESCE(tgt.targets, 0) = 0
                    OR (NOT COALESCE(tgt.excluded, FALSE)
                        AND (COALESCE(tgt.inclusions, 0) = 0
                             OR COALESCE(tgt.included, FALSE))))
               -- Each scope must either match this request or be unset. A page
               -- scoped to another market must not surface here just because it
               -- shares a store.
               AND (p.website_market_id IS NULL OR p.website_market_id = CAST(? AS uuid))
               AND (p.website_id        IS NULL OR p.website_id        = CAST(? AS uuid))
             -- Scope decides where, targeting decides who: a page built for this
             -- market outranks a global one aimed at this shopper, and within
             -- one scope a targeted version outranks the everyone-page.
             ORDER BY (p.website_market_id IS NOT NULL) DESC,
                      (p.website_id IS NOT NULL) DESC,
                      (COALESCE(tgt.targets, 0) > 0) DESC,
                      COALESCE(tgt.priority, 0) DESC
             LIMIT 1
            """,
            (rs, n) -> new Row(rs.getObject("version_id", UUID.class), rs.getString("title")),
            scope.language(), scope.country(), slug, scope.storeCode(),
            scope.websiteMarketId(), scope.websiteId());

        if (rows.isEmpty()) return ContentPage.notPublished(slug);
        Row row = rows.get(0);

        List<ContentComponent> components = jdbc.query("""
            SELECT c.id, c.component_type, psc.position, ct.content
              FROM page_slot_component psc
              JOIN cms_component c ON c.id = psc.component_id
              JOIN cms_page_version v ON v.id = psc.page_version_id
              JOIN cms_page cp ON cp.id = v.page_id
              JOIN store cs ON cs.id = cp.store_id
              -- Same fallback as the title. Without it a supported language with
              -- no authored copy renders every component with empty fields.
              LEFT JOIN LATERAL (
                  SELECT tr.content FROM cms_component_translation tr
                   WHERE tr.component_id = c.id
                   ORDER BY (tr.locale = ?) DESC, (tr.locale = cs.default_locale) DESC, tr.locale
                   LIMIT 1
              ) ct ON TRUE
             WHERE psc.page_version_id = ? AND c.status = 'PUBLISHED'
             ORDER BY psc.position
            """,
            (rs, n) -> new ContentComponent(
                rs.getObject("id", UUID.class).toString(),
                rs.getString("component_type"),
                rs.getInt("position"),
                fields(rs.getString("content"))),
            scope.language(), row.versionId());

        return new ContentPage(slug, row.title(), true, components);
    }

    private Map<String, Object> fields(String value) {
        try {
            return value == null ? Map.of() : json.readValue(value, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
