package com.fashion.commerce.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import com.fashion.commerce.user.api.StaffPermissionDirectory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Which routes need a token.
 *
 * <p>Only the filter chain lives here. How tokens are signed and verified is the
 * identity module's business — see {@code UserSecurityConfig} — so this class
 * needs nothing from inside another module.
 *
 * <p>Sessions are disabled outright: a storefront that issues JWTs and also keeps
 * a server session ends up with two sources of truth about who the caller is, and
 * they drift. CSRF is off for the same reason — there is no cookie for an
 * attacker's site to cause the browser to send.
 */
@Configuration
class SecurityConfig {

    /**
     * Granted to every staff token whatever its roles, so routes meant for "any
     * operator" can say so. Not a role or a permission code, so it can never be
     * assigned from the role administration screens.
     */
    static final String STAFF_PRINCIPAL = "PRINCIPAL_STAFF";

    private final StaffPermissionDirectory permissions;

    SecurityConfig(StaffPermissionDirectory permissions) { this.permissions = permissions; }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(adminCorsConfigurationSource()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(headers -> headers
                // This origin serves JSON, not pages — the storefront and back
                // office are separate deployments that call it as an API. The
                // one HTML this server can still emit is Spring Boot's own error
                // page, to a browser that navigated here directly (a stray link,
                // a mistyped URL) rather than sent an Accept header asking for
                // JSON. That page is static and carries no third-party or
                // attacker-controlled content, so "load nothing" is not merely
                // safe here, it is the correct policy for the entire origin.
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'none'; frame-ancestors 'none'; base-uri 'none'"))
                // Spring Security's other defaults (nosniff, deny framing, HSTS)
                // already cover the rest; only Referrer-Policy was actually
                // absent when checked against a real response.
                .referrerPolicy(referrer -> referrer
                    .policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
            .authorizeHttpRequests(auth -> auth
                // Browsing and the whole guest path stay open: requiring a login to
                // see a product page, or to build a cart, would be a conversion
                // disaster and is not a security boundary.
                //
                // The webhook authenticates by HMAC signature rather than a bearer
                // token — the provider has no way to hold one — and an unsigned
                // request is rejected with 401 inside the service.
                //
                // /simulator/** is the stand-in 3PL and vendor (see
                // DispatchSimulatorController). It is open for the same reason
                // the webhooks are: the caller is our own dispatcher acting as
                // a client of somebody else's API, holding no staff token. It
                // exposes nothing real — it invents shipment ids — and the
                // whole controller is absent unless the simulator is enabled.
                //
                // /graphql is the storefront API in another shape: open like
                // /storefront/**, with a shopper's token still read when sent,
                // and cart ownership enforced per operation by the same guard.
                .requestMatchers("/storefront/**", "/auth/**", "/webhooks/**",
                                 "/simulator/**", "/actuator/health", "/graphql").permitAll()

                // The OAuth2 token endpoint is how a client obtains the token
                // every OCC route requires, so it cannot itself require one.
                // It authenticates by client credentials in the request body.
                .requestMatchers("/authorizationserver/oauth/token").permitAll()

                // The OCC surface is oauth2-secured, as its contract declares.
                // `basic` is the catalogue-read scope: an authenticated client
                // without it gets 403 rather than 401, which is the distinction
                // the contract draws and an OCC client branches on.
                .requestMatchers("/occ/v2/**").hasAuthority("SCOPE_basic")

                // Everything under /account is personal data: profile, addresses,
                // wishlist. Ownership is additionally enforced in every query.
                .requestMatchers("/account/**").authenticated()

                // Signing in is open; everything else under /staff is not, and
                // ADMIN specifically — an operator must not be able to widen
                // their own roles or create a second account for themselves.
                .requestMatchers("/staff/auth/**").permitAll()
                .requestMatchers("/staff/operators/**").hasRole("ADMIN")
                // Role/permission administration is the same trust boundary as
                // operator management: an operator must not be able to widen
                // their own or anyone else's capabilities.
                .requestMatchers("/staff/roles/**", "/staff/permissions/**").hasRole("ADMIN")
                // Any staff member, but only staff: a shopper's token is signed by
                // the same key, so "authenticated" alone would let it through.
                .requestMatchers("/staff/**").hasAuthority(STAFF_PRINCIPAL)

                // Back-office writes, guarded by role rather than merely by
                // being logged in: the person counting a shelf should not be
                // able to reprice it.
                .requestMatchers("/admin/v1/catalog/**").hasAnyRole("ADMIN", "MERCHANDISER")
                .requestMatchers("/admin/v1/prices/generate-market-prices/**")
                    .hasAuthority("MARKET_PRICE_MANAGE")
                .requestMatchers(HttpMethod.GET, "/admin/v1/prices/**").hasAuthority("PRICE_VIEW")
                .requestMatchers("/admin/v1/prices/**").hasAuthority("PRICE_MANAGE")
                .requestMatchers(HttpMethod.GET, "/admin/v1/price-lists/**").hasAuthority("PRICE_LIST_VIEW")
                .requestMatchers("/admin/v1/price-lists/**").hasAuthority("PRICE_LIST_MANAGE")
                .requestMatchers(HttpMethod.GET, "/admin/v1/fx-rates/**").hasAuthority("FX_RATE_VIEW")
                .requestMatchers("/admin/v1/fx-rates/**").hasAuthority("FX_RATE_MANAGE")
                .requestMatchers("/admin/v1/price-rounding-rules/**")
                    .hasAuthority("PRICE_ROUNDING_MANAGE")

                // Rules and overrides carry the customer dimensions that left
                // price_list in V60, so they inherit that scope's authority
                // rather than the generic price one: seeing what an
                // organization negotiated is a narrower privilege than seeing
                // what a market charges.
                .requestMatchers(HttpMethod.GET, "/admin/v1/price-rules/**")
                    .hasAuthority("PRICE_RULE_VIEW")
                .requestMatchers("/admin/v1/price-rules/**").hasAuthority("PRICE_RULE_MANAGE")
                .requestMatchers(HttpMethod.GET, "/admin/v1/price-overrides/**")
                    .hasAuthority("PRICE_OVERRIDE_VIEW")
                .requestMatchers("/admin/v1/price-overrides/**")
                    .hasAuthority("PRICE_OVERRIDE_MANAGE")
                .requestMatchers("/admin/v1/tax/**").hasAnyRole("ADMIN", "MERCHANDISER")

                // Taking a promotion live (or pausing/retiring one) is gated to
                // marketing leadership and admin — matches PROMOTION_ACTIVATE in
                // the seeded permission table, which a merchandiser does not
                // hold even though they can author the promotion. Matched before
                // the broader promotions rule below.
                .requestMatchers("/admin/v1/promotions/*/publish",
                                 "/admin/v1/promotions/*/deactivate",
                                 "/admin/v1/promotions/*/archive")
                    .hasAnyRole("ADMIN", "MARKETING_MANAGER")
                .requestMatchers("/admin/v1/promotions/**")
                    .hasAnyRole("ADMIN", "MERCHANDISER", "MARKETING_MANAGER")
                // Coupons carry no separate activate-tier permission in the seed —
                // VOUCHER_CREATE is the only grant, so the same roles manage the
                // whole lifecycle. A coupon does nothing until it names a
                // published promotion, which is where the real gate already is.
                .requestMatchers("/admin/v1/coupons/**")
                    .hasAnyRole("ADMIN", "MERCHANDISER", "MARKETING_MANAGER")

                // Read-only cart-recovery visibility — open to whoever might act
                // on it: a merchandiser planning a win-back campaign, or support
                // helping a shopper who called in about a stuck checkout.
                .requestMatchers("/admin/v1/carts/**")
                    .hasAnyRole("ADMIN", "MERCHANDISER", "CUSTOMER_SERVICE")
                // Reading one product's stock is part of looking at that
                // product, so it follows the catalogue's audience rather than
                // the warehouse's. Ahead of the /stock/** rule below, which
                // would otherwise keep a merchandiser off their own product's
                // Stock tab. Every write stays with ADMIN and INVENTORY.
                .requestMatchers(HttpMethod.GET, "/admin/v1/stock/products/**")
                    .hasAnyRole("ADMIN", "INVENTORY", "MERCHANDISER")
                .requestMatchers("/admin/v1/stock/**").hasAnyRole("ADMIN", "INVENTORY")
                .requestMatchers("/admin/v1/warehouses/**").hasAnyRole("ADMIN", "INVENTORY")

                // Which 3PL or vendor a site dispatches through, and the
                // endpoint it is reached at — the same operational ownership
                // as the warehouses above, and repointing one redirects every
                // future parcel, so it is held to the same roles rather than
                // being left under a broader admin rule.
                .requestMatchers("/admin/v1/fulfilment-partners/**").hasAnyRole("ADMIN", "INVENTORY")
                .requestMatchers("/admin/v1/search/**").hasAnyRole("ADMIN", "MERCHANDISER")

                // Currency, locale and checkout policy are load-bearing for every
                // price and cart in the system — a bigger blast radius than a
                // merchandiser's usual writes, so changing a store is ADMIN/
                // STORE_MANAGER-only (V24's own narrower role for this surface,
                // the same shape MEDIA_MANAGER already established for media
                // configuration). Reading the store list is not: Publications
                // and Promotions both need it to populate a store picker, and a
                // merchandiser who can already publish to a store or run a
                // campaign on it can certainly be told the store exists.
                // Matched before the write rule. This also covers the nested
                // /admin/v1/stores/{id}/websites and .../locations routes,
                // which share this same prefix.
                // Choosing a storefront's departments is merchandising, not
                // store configuration — the same judgement as publishing into
                // them. Ahead of the /stores/** rules below, which would
                // otherwise claim it for the store-management roles.
                .requestMatchers("/admin/v1/stores/*/navigation/**")
                    .hasAuthority("CATEGORY_NAVIGATION_MANAGE")

                // Which catalogs a store carries is both store configuration and
                // catalogue work, so it admits either role. Ahead of the
                // /stores/** rules below, which would give it to store
                // managers alone.
                .requestMatchers("/admin/v1/stores/*/catalogs/**")
                    .hasAnyRole("ADMIN", "STORE_MANAGER", "CATALOG_MANAGER")

                .requestMatchers(HttpMethod.GET, "/admin/v1/stores/**")
                    .hasAnyRole("ADMIN", "MERCHANDISER", "MARKETING_MANAGER", "STORE_MANAGER")
                .requestMatchers("/admin/v1/stores/**").hasAnyRole("ADMIN", "STORE_MANAGER")

                // Walking the catalog hierarchy. The same audience as the
                // catalogue itself — a merchandiser opening a store to see what
                // is in it is doing their own job, not store administration.
                .requestMatchers(HttpMethod.GET, "/admin/v1/catalogs/**", "/admin/v1/categories/**")
                    .hasAnyRole("ADMIN", "MERCHANDISER", "STORE_MANAGER", "CATALOG_MANAGER")

                // Moving a category between catalogs is merchandising: it decides
                // which storefronts can sell what is under it. Matched before the
                // catalog-lifecycle rule below so /categories/** is not swept up
                // by it.
                .requestMatchers("/admin/v1/categories/*/catalog")
                    .hasAnyRole("ADMIN", "MERCHANDISER", "CATALOG_MANAGER")

                // Creating, renaming, archiving a catalog and choosing the
                // default. A narrower audience than reading them: archiving one
                // takes merchandise off whatever carries it, and the default is
                // where every category created without a catalog named lands.
                .requestMatchers("/admin/v1/catalogs/**")
                    .hasAnyRole("ADMIN", "CATALOG_MANAGER")

                // The flat /admin/v1/websites/{id} routes (get/update/status) —
                // not covered by the /stores/** prefix above — get the same policy.
                // Reusable Market definitions, authorised on permissions rather
                // than role names. role_permission was previously written by
                // migrations and read by nothing — granting MARKET_EDIT to a new
                // role changed nothing, because every rule named roles directly.
                //
                // Read is wider than write for the same reason store reads are: a
                // merchandiser choosing a market for a promotion needs to see
                // them, not edit them.
                .requestMatchers(HttpMethod.GET, "/admin/v1/markets/**")
                    .hasAuthority("MARKET_VIEW")
                // Assortment is a merchandising act, not market configuration:
                // deciding what sells in a country is the same judgement as
                // publishing it, and is gated with PRODUCT_PUBLISH rather than
                // the MARKET_EDIT that governs the market's own settings.
                // Placed before the /markets/** catch-all below, which would
                // otherwise claim it for MARKET_EDIT.
                .requestMatchers("/admin/v1/markets/*/products/**")
                    .hasAuthority("PRODUCT_PUBLISH")
                .requestMatchers(HttpMethod.PATCH, "/admin/v1/markets/*/status")
                    .hasAuthority("MARKET_ACTIVATE")
                .requestMatchers("/admin/v1/markets/*/countries/**")
                    .hasAuthority("MARKET_COUNTRY_MANAGE")
                .requestMatchers(HttpMethod.POST, "/admin/v1/markets").hasAuthority("MARKET_CREATE")
                .requestMatchers("/admin/v1/markets/**").hasAuthority("MARKET_EDIT")

                // The same split for a Market as configured on a Website.
                .requestMatchers(HttpMethod.GET, "/admin/v1/websites/*/markets/**")
                    .hasAuthority("WEBSITE_MARKET_VIEW")
                .requestMatchers(HttpMethod.PATCH, "/admin/v1/websites/*/markets/*/status")
                    .hasAuthority("WEBSITE_MARKET_ACTIVATE")
                .requestMatchers(HttpMethod.PATCH, "/admin/v1/websites/*/markets/*/default")
                    .hasAuthority("WEBSITE_MARKET_ACTIVATE")
                .requestMatchers("/admin/v1/websites/*/markets/**")
                    .hasAuthority("WEBSITE_MARKET_MANAGE")

                .requestMatchers(HttpMethod.GET, "/admin/v1/websites/**")
                    .hasAnyRole("ADMIN", "MERCHANDISER", "MARKETING_MANAGER", "STORE_MANAGER")
                .requestMatchers("/admin/v1/websites/**").hasAnyRole("ADMIN", "STORE_MANAGER")

                // Every other operator's own actions — ADMIN-only, and no
                // narrower permission was ever seeded for it. Seeing what a
                // colleague did is a different thing from doing your own job.
                .requestMatchers("/admin/v1/audit/**").hasRole("ADMIN")

                // Matches REPORT_VIEW's seeded holders exactly: a merchandiser
                // wants best-sellers, finance and the read-only report role
                // want all three, and nobody else was ever granted this.
                .requestMatchers("/admin/v1/reports/**")
                    .hasAnyRole("ADMIN", "MERCHANDISER", "FINANCE_MANAGER", "REPORT_VIEWER")

                // Storage/URL configuration is a different trust boundary than
                // uploading a photo — matches MEDIA_CONFIGURATION_MANAGE's
                // seeded holders exactly (ADMIN/SUPER_ADMIN/MEDIA_MANAGER).
                // Matched before the broader media rule below.
                .requestMatchers("/admin/v1/media/configuration/**")
                    .hasAnyRole("ADMIN", "SUPER_ADMIN", "MEDIA_MANAGER")
                // Everyday asset management — matches MEDIA_ASSET_MANAGE's
                // seeded holders: catalog/content/merchandising can all
                // upload and assign, only the two roles above can touch
                // where those files live or what URL scheme serves them.
                .requestMatchers("/admin/v1/media/**")
                    .hasAnyRole("ADMIN", "SUPER_ADMIN", "MEDIA_MANAGER", "CATALOG_MANAGER",
                                "CONTENT_MANAGER", "MERCHANDISER")

                // Editorial pages can be authored in Backoffice or synchronized
                // through the same API by an external CMS integration account.
                // Approving a staged change to a live page is its own
                // capability, so an author-only role can be created later
                // without also granting the right to put its own work online.
                .requestMatchers("/admin/v1/cms/menus/**").hasAuthority("CMS_MENU_MANAGE")
                .requestMatchers("/admin/v1/cms/pages/segments/**")
                    .hasAuthority("CMS_SEGMENT_MANAGE")
                .requestMatchers("/admin/v1/cms/pages/*/approve")
                    .hasAuthority("CMS_CONTENT_APPROVE")
                .requestMatchers("/admin/v1/cms/**").hasAuthority("CMS_CONTENT_MANAGE")

                // Returns are split deliberately. Customer service decides
                // whether one is accepted and books the collection; certifying
                // that a garment came back resellable, and releasing the money,
                // belong to the warehouse. The person who wants the customer
                // happy should not also be the one signing off the inspection.
                .requestMatchers("/admin/v1/returns/*/inspect",
                                 "/admin/v1/returns/*/refund")
                    .hasAnyRole("ADMIN", "INVENTORY")
                .requestMatchers("/admin/v1/returns/**")
                    .hasAnyRole("ADMIN", "CUSTOMER_SERVICE", "INVENTORY")

                // Support reads reviews all day; letting them moderate is the
                // point of having the role at all.
                .requestMatchers("/admin/v1/reviews/**")
                    .hasAnyRole("ADMIN", "MERCHANDISER", "CUSTOMER_SERVICE")

                // A direct refund, outside the Returns flow's inspection step —
                // money moving on staff say-so alone, so ADMIN-only. Must be
                // matched before the broader /admin/v1/orders/** rule below.
                .requestMatchers("/admin/v1/orders/*/refund").hasRole("ADMIN")

                // Every consignment action — dispatch, prepare, re-source — is
                // warehouse work, not customer-service work: it hands real goods
                // to a 3PL or a vendor and captures the customer's payment on the
                // way out (see PaymentCaptureOnDispatch). Customer service can
                // read every order under the rule below but must not move one.
                // Matched before that broader rule, and deliberately the whole
                // consignments subtree rather than one verb: a rule naming only
                // /dispatch left prepare and source falling through to the
                // customer-service rule, where warehouse staff were refused.
                .requestMatchers("/admin/v1/orders/*/consignments/**")
                    .hasAnyRole("ADMIN", "INVENTORY")

                // Every order across every customer — the back-office view
                // customer service needs for triage, not the storefront's
                // self-service lookup scoped to one shopper's session.
                .requestMatchers("/admin/v1/orders/**")
                    .hasAnyRole("ADMIN", "CUSTOMER_SERVICE")

                // A PII-scrub is a different decision than a suspension — ADMIN-only,
                // matched before the broader customers rule below.
                .requestMatchers("/admin/v1/customers/*/close").hasRole("ADMIN")
                .requestMatchers("/admin/v1/customers/**")
                    .hasAnyRole("ADMIN", "CUSTOMER_SERVICE")

                // Admin routes with no role rule of their own (the dashboard, the
                // environment badge) are open to every operator — never to a
                // shopper, whose token is otherwise just as "authenticated".
                .requestMatchers("/admin/**").hasAuthority(STAFF_PRINCIPAL)

                // Product imagery, served as static resources. An <img src>
                // cannot carry an Authorization header, and requiring one would
                // also make the responses uncacheable by a CDN — which is the
                // wrong trade for bytes we publish deliberately.
                .requestMatchers("/media/**").permitAll()

                // Deny by default.
                //
                // This line is the point of the change. With permitAll here, an
                // endpoint added without a matching rule shipped open and
                // nothing said so — the failure mode was a quiet hole in
                // production. Closed by default turns the same mistake into a
                // 403 in a test, which is where you want to find it.
                //
                // Nothing above this line changes behaviour; every route that
                // worked before still matches an explicit rule.
                .anyRequest().denyAll())
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt
                .jwtAuthenticationConverter(staffAwareConverter())))
            .build();
    }

    /**
     * CORS for the admin/backoffice paths only. The storefront needs none of
     * this — its own browser calls are same-origin behind whatever serves it
     * — but the backoffice is a genuinely separate deployed Angular app
     * (commerce-platform/backoffice) once it leaves local dev.
     *
     * <p>It applies in local dev too, despite {@code ng serve}'s proxy making
     * every call same-origin: a browser still sends {@code Origin} on a
     * same-origin POST, so the sign-in request is checked here like any other.
     * That is why {@code localhost:4300} is not a guess — it is the backoffice's
     * dev-server port, pinned in its own {@code angular.json}. Serving the
     * backoffice anywhere else makes this bean reject its login with a bodyless
     * 403 that the console can only report as "sign-in failed". Move one and
     * move the other.
     *
     * <p>No credentials (cookies): the backoffice authenticates with a
     * bearer token in an {@code Authorization} header, which CORS does not
     * gate the way it gates cookie-carrying requests.
     */
    @Bean
    CorsConfigurationSource adminCorsConfigurationSource() {
        CorsConfiguration admin = new CorsConfiguration();
        List<String> origins = new ArrayList<>(List.of("http://localhost:4300"));
        String configured = System.getenv("COMMERCE_BACKOFFICE_ORIGIN");
        if (configured != null && !configured.isBlank()) origins.add(configured);
        admin.setAllowedOrigins(origins);
        admin.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        admin.setAllowedHeaders(List.of("Authorization", "Content-Type"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/admin/**", admin);
        source.registerCorsConfiguration("/staff/**", admin);
        return source;
    }

    /**
     * Turns the token's {@code roles} claim into Spring authorities — both the
     * roles themselves and the permissions those roles carry.
     *
     * <p>Roles are prefixed with {@code ROLE_} because {@code hasRole} adds that
     * prefix before comparing — without it every role check silently fails
     * closed, which looks like a permissions bug and is the sort of thing that
     * gets "fixed" by loosening the rule. Permissions are added unprefixed, for
     * {@code hasAuthority}.
     *
     * <p>Permissions are resolved from {@code role_permission} per request rather
     * than carried in the token. That table was previously written by migrations
     * and read by nothing: granting {@code MARKET_EDIT} to a role changed
     * nothing, because every rule named roles directly. Resolving here also means
     * a revoke takes effect on the next request rather than whenever the token
     * happens to expire.
     *
     * <p>Only staff tokens carry roles, so a shopper's token produces no
     * authorities and cannot satisfy any of the rules above.
     */
    private Converter<Jwt, AbstractAuthenticationToken> staffAwareConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Collection<GrantedAuthority> authorities =
                new JwtGrantedAuthoritiesConverter().convert(jwt);
            if (!"staff".equals(jwt.getClaimAsString("typ"))) return authorities;
            authorities.add(new SimpleGrantedAuthority(STAFF_PRINCIPAL));

            List<String> roles = jwt.getClaimAsStringList("roles");
            if (roles == null) return authorities;

            roles.forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role)));
            permissions.permissionsFor(roles)
                .forEach(permission -> authorities.add(new SimpleGrantedAuthority(permission)));
            return authorities;
        });
        return converter;
    }
}
