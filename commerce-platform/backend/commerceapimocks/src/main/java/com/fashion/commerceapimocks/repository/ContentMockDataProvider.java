package com.fashion.commerceapimocks.repository;

import com.fashion.commerceapimocks.fixture.MockFixtureLoader;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;

/**
 * Headless-CMS page bodies, from {@code mock-data/content/}.
 *
 * <p>Like the notification provider, this contract is <em>proposed</em> rather
 * than transcribed: no CMS is contracted yet, so the shape here is the one
 * {@code ContentDirectory} asks for and should be revisited when a vendor is
 * chosen. It is written to the smallest thing a headless CMS could plausibly
 * return — a page of typed components with opaque field maps — so that adopting
 * a real one is a mapping change in the adapter rather than a change to
 * everything that reads content.
 *
 * <h2>The market changes the answer</h2>
 *
 * Deliberately not one fixed page. A mock that returned the same content for
 * every market would let market-specific content look implemented while nothing
 * actually varied by market — the exact bug §22 exists to prevent, made
 * invisible by the test double meant to prove it works.
 */
@Component
public class ContentMockDataProvider implements MockDataProvider {

    private final MockFixtureLoader fixtures;

    ContentMockDataProvider(MockFixtureLoader fixtures) { this.fixtures = fixtures; }

    @Override
    public String integration() { return "content"; }

    /** The page a market has published, varied by market so the difference is visible. */
    public Map<String, Object> page(String slug, String market) {
        String scope = market == null || market.isBlank() ? "default" : market;
        boolean gulf = scope.toUpperCase(Locale.ROOT).contains("GULF")
            || scope.toUpperCase(Locale.ROOT).contains("AE");

        return fixtures.load(integration(), "home-page", Map.ofEntries(
            Map.entry("slug", slug),
            Map.entry("title", gulf ? "Ramadan Edit" : "Festive Edit"),
            Map.entry("heroId", deterministicId("cmp_hero", scope + "/" + slug)),
            Map.entry("heroHeadline", gulf ? "Woven for Ramadan" : "Woven for the Season"),
            Map.entry("heroSubhead", gulf
                ? "Modest silhouettes in silk and gota"
                : "Banarasi silk, chikankari and gota"),
            Map.entry("heroCtaLabel", "Shop the collection"),
            Map.entry("heroCtaHref", gulf ? "/c/ramadan" : "/c/festive"),
            Map.entry("railId", deterministicId("cmp_rail", scope + "/" + slug)),
            Map.entry("railHeading", gulf ? "Abaya and kaftan" : "Kurtas and sarees"),
            Map.entry("railCategory", gulf ? "modest-wear" : "ethnic-wear")));
    }

    /** What a healthy CMS says about a slug nobody has published here. */
    public Map<String, Object> notFound(String slug, String market) {
        return fixtures.load(integration(), "page-not-found", Map.of(
            "slug", slug, "market", market == null ? "" : market));
    }
}
