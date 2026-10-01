package com.fashion.commerceapimocks.controller;

import com.fashion.commerceapimocks.repository.ContentMockDataProvider;
import com.fashion.commerceapimocks.service.MockCorrelation;
import com.fashion.commerceapimocks.service.MockResponseBuilder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * A headless CMS.
 *
 * <p>Stands in for the content platform marketing authors in. The contract is
 * proposed rather than transcribed — no vendor is contracted — so it is kept to
 * the smallest shape a headless CMS could plausibly serve: a page of typed
 * components carrying opaque field maps.
 *
 * <h2>404 is a feature here</h2>
 *
 * A slug with no page in this market answers 404, and the platform's adapter
 * turns that into "not published" rather than an outage. A mock that always
 * returned a page would make the distinction between "nobody wrote this" and
 * "the CMS is down" untestable — which is the one distinction this integration
 * exists to keep.
 */
@RestController
@Tag(name = "Content mocks", description = "Headless CMS stand-in")
class ContentMockController {

    /** The slug the fixture has content for; anything else is genuinely absent. */
    private static final String PUBLISHED_SLUG = "home";

    private final MockResponseBuilder responses;
    private final ContentMockDataProvider data;

    ContentMockController(MockResponseBuilder responses, ContentMockDataProvider data) {
        this.responses = responses;
        this.data = data;
    }

    @Operation(summary = "Fetch a published page for one market")
    @GetMapping("/mock/content/v1/pages/{slug}")
    ResponseEntity<Object> page(@PathVariable String slug,
                                @RequestParam(required = false) String market,
                                @RequestParam(required = false) String website,
                                @RequestParam(required = false) String country,
                                @RequestParam(required = false) String language,
                                HttpServletRequest request) {
        if (!PUBLISHED_SLUG.equalsIgnoreCase(slug)) {
            // Deliberately outside respond(): this is the CMS answering, not the
            // mock failing, and routing it through the failure machinery would
            // let a scenario turn a real "not published" into a fake outage.
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .header(MockCorrelation.HEADER, MockCorrelation
                    .contextFor("content", "pages", request).correlationId())
                .body(data.notFound(slug, market));
        }
        return responses.respond(
            MockCorrelation.contextFor("content", "pages", request),
            () -> data.page(slug, market));
    }
}
