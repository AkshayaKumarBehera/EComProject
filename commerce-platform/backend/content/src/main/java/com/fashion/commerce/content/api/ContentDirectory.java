package com.fashion.commerce.content.api;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Editorial content, read for one commerce context.
 *
 * <p>This platform <b>consumes</b> content; it does not author or store it.
 * Hero slides, campaign rails and static pages are written by marketing in a
 * headless CMS, and a copy kept here would be a second version of the truth that
 * an editor cannot see and therefore cannot correct.
 *
 * <h2>Content is requested per market, not per store (§22)</h2>
 *
 * A request carries the whole resolved context — website, market, country,
 * language — because the same slug is a different page in different markets. The
 * Gulf home page is not the Indian one translated; it is a different campaign
 * with different products and different law about what may be claimed in an
 * advert. Passing only a store code would make those the same page.
 *
 * <h2>Absent is not broken</h2>
 *
 * The two failure shapes must not be conflated, which is why they are different
 * types rather than an empty list in both cases:
 *
 * <ul>
 *   <li><b>Nothing published</b> — a healthy CMS with no page for this market.
 *       A real answer: the storefront renders its own fallback.</li>
 *   <li><b>The CMS is unreachable</b> — a {@link ContentUnavailableException}.
 *       Never an empty page, because an empty page during an outage looks
 *       exactly like an editor having published nothing, and nobody investigates
 *       a market that merely looks unloved.</li>
 * </ul>
 */
public interface ContentDirectory {

    /**
     * Which market's content to fetch.
     *
     * <p>Carries both codes and ids. The codes are what an external CMS is
     * addressed by — a vendor knows {@code GULF}, not a UUID from this database
     * — while local delivery resolves scope by id, because that is what
     * {@code cms_page} is keyed on.
     *
     * <p>The first field used to be called {@code websiteCode} and was passed a
     * <em>store</em> code, which the local SQL then joined to {@code store.code}.
     * It worked, and it was a name that lied — the first genuine website code to
     * be passed would have silently matched nothing.
     *
     * @param storeCode the store, always present
     * @param websiteCode the site the request resolved to, or null on a
     *        store-only context
     * @param marketCode the market, or null on a store-only context — a
     *        pre-market client still gets a page, it simply gets the global one
     */
    record ContentScope(String storeCode, String websiteCode, String marketCode,
                        UUID websiteId, UUID websiteMarketId,
                        String country, String language) {

        /** A pre-market context: a store, and nothing narrower. */
        public static ContentScope ofStore(String storeCode, String country, String language) {
            return new ContentScope(storeCode, null, null, null, null, country, language);
        }
    }

    /**
     * One authored block on a page.
     *
     * @param type the CMS's own component type — {@code hero}, {@code rail},
     *        {@code banner}, {@code richText}. Deliberately a string: the set is
     *        the CMS's to extend, and an enum here would mean a platform release
     *        every time marketing adds a block.
     * @param fields the component's payload, passed through as authored. This
     *        module does not interpret it — rendering is the storefront's job,
     *        and a platform that reshaped editorial payloads would need a
     *        release whenever a template changed.
     */
    record ContentComponent(String id, String type, int position,
                            Map<String, Object> fields) {}

    /**
     * @param published false when the CMS holds no page for this slug in this
     *        market. Explicit rather than implied by an empty component list,
     *        because "published but currently empty" is a state an editor can
     *        create and has to be able to see.
     */
    record ContentPage(String slug, String title, boolean published,
                       List<ContentComponent> components) {

        /** A real answer meaning the CMS has nothing here. */
        public static ContentPage notPublished(String slug) {
            return new ContentPage(slug, null, false, List.of());
        }
    }

    /**
     * @throws ContentUnavailableException when the CMS cannot be reached or
     *         answers with an error. Never returns a fabricated page: content
     *         invented by this platform is content no editor approved.
     */
    ContentPage page(String slug, ContentScope scope);
}
