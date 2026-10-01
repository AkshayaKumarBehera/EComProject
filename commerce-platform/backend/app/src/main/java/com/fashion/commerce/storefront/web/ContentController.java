package com.fashion.commerce.storefront.web;

import com.fashion.commerce.content.api.ContentDirectory;
import com.fashion.commerce.content.api.ContentDirectory.ContentPage;
import com.fashion.commerce.content.api.ContentDirectory.ContentScope;
import com.fashion.commerce.content.api.ContentUnavailableException;
import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.regex.Pattern;

/**
 * Editorial content for the market the request resolved to (§22).
 *
 * <p>The storefront asks for a slug; the market comes from the resolved commerce
 * context, never from the request. That is the point of routing content through
 * this platform rather than letting the storefront call the CMS directly: a
 * browser that could name its own market would be choosing which country's
 * campaign — and which country's advertising claims — it sees.
 *
 * <p>Public and unauthenticated, like the rest of {@code /storefront/**}: a
 * guest sees the home page before they could hold any token.
 */
@RestController
@RequestMapping("/storefront/v1/content")
class ContentController {

    /**
     * Slugs are a path segment in someone else's URL, so they are constrained
     * rather than trusted: no slashes, no dots, nothing that could climb out of
     * {@code /pages/{slug}} into another of the CMS's endpoints.
     */
    private static final Pattern SLUG = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}");

    private final ContentDirectory content;

    ContentController(ContentDirectory content) { this.content = content; }

    /**
     * @param available false when the CMS could not be read. Distinct from
     *        {@code published}, and the distinction is the whole design: a
     *        storefront may render its own fallback for either, but only one of
     *        them means something is broken.
     */
    record ContentPageView(String slug, String title, boolean available, boolean published,
                           String marketCode, java.util.List<ComponentView> components) {}

    record ComponentView(String id, String type, int position,
                         java.util.Map<String, Object> fields) {}

    @GetMapping("/pages/{slug}")
    ContentPageView page(@PathVariable String slug) {
        if (!SLUG.matcher(slug).matches()) {
            throw BusinessException.badRequest("content.invalid_slug",
                "'" + slug + "' is not a valid page name");
        }
        CommerceContext context = CommerceContextHolder.find()
            .orElseThrow(() -> BusinessException.badRequest("context.unresolved",
                "No site could be resolved for this request"));

        // The whole resolved scope: codes for an external CMS, which knows
        // business codes rather than this database's ids, and ids for local
        // delivery, which is what cms_page is keyed on.
        ContentPage page = content.page(slug, new ContentScope(
            context.storeCode(), context.websiteCode(), context.marketCode(),
            context.websiteId(), context.websiteMarketId(),
            context.country(), context.language()));

        return new ContentPageView(page.slug(), page.title(), true, page.published(),
            context.marketCode(),
            page.components().stream()
                .map(c -> new ComponentView(c.id(), c.type(), c.position(), c.fields()))
                .toList());
    }

    /**
     * A CMS outage answers 503, not an empty page.
     *
     * <p>An empty page would be indistinguishable from an editor who published
     * nothing: the storefront would render its fallback, the campaign would be
     * silently missing in every market, and no alert would fire because every
     * response was a 200. 503 is also the status a CDN and a monitor already
     * understand as "try again", which an empty 200 is not.
     */
    @org.springframework.web.bind.annotation.ExceptionHandler(ContentUnavailableException.class)
    org.springframework.http.ResponseEntity<org.springframework.http.ProblemDetail>
            unavailable(ContentUnavailableException failure) {
        org.springframework.http.ProblemDetail problem =
            org.springframework.http.ProblemDetail.forStatus(
                org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE);
        problem.setTitle("content.unavailable");
        problem.setDetail("Content for '" + failure.slug() + "' is temporarily unavailable");
        problem.setProperty("code", "content.unavailable");
        return org.springframework.http.ResponseEntity
            .status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
            .body(problem);
    }
}
