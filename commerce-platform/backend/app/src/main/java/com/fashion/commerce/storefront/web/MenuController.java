package com.fashion.commerce.storefront.web;

import com.fashion.commerce.content.api.ContentDirectory.ContentScope;
import com.fashion.commerce.content.api.MenuDirectory;
import com.fashion.commerce.content.api.MenuDirectory.Menu;
import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.shared.context.CommerceContextHolder;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Storefront menus for the market the request resolved to.
 *
 * <p>The menu a shopper sees is decided by the resolved context, never by the
 * request — the same rule content follows, and for the same reason: a browser
 * that could name its own market would be choosing which country's campaign
 * links it is shown.
 */
@RestController
@RequestMapping("/storefront/v1/menus")
class MenuController {

    private static final Pattern CODE = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}");

    /** Mirrors the {@code cms_menu.location} CHECK constraint. */
    private static final Set<String> LOCATIONS = Set.of("HEADER", "FOOTER", "MEGA", "SIDEBAR");

    private final MenuDirectory menus;

    MenuController(MenuDirectory menus) { this.menus = menus; }

    /**
     * @return 404 when no menu of this code is published here. A storefront with
     *         no footer configured renders its own, which is a layout decision
     *         rather than an error — but the client has to be able to tell the
     *         difference between "no menu" and "an empty one".
     */
    @GetMapping("/{code}")
    ResponseEntity<Menu> menu(@PathVariable String code) {
        if (!CODE.matcher(code).matches()) {
            throw BusinessException.badRequest("menu.invalid_code",
                "'" + code + "' is not a valid menu name");
        }
        CommerceContext context = CommerceContextHolder.find()
            .orElseThrow(() -> BusinessException.badRequest("context.unresolved",
                "No site could be resolved for this request"));

        return menus.menu(code, scopeOf(context))
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * The menu published into one slot of the layout.
     *
     * <p>Sits under {@code /at/} rather than at the root so it cannot collide
     * with a menu whose code happens to be {@code header}.
     *
     * @return 404 when this storefront publishes no menu into that slot — the
     *         ordinary case, and what tells the header to fall back to the
     *         navigation it derives from the catalogue.
     */
    @GetMapping("/at/{location}")
    ResponseEntity<Menu> menuAt(@PathVariable String location) {
        // Checked against the schema's own CHECK constraint rather than passed
        // through: an unknown slot is a caller mistake worth naming, not a
        // lookup that quietly finds nothing.
        String slot = location.toUpperCase(Locale.ROOT);
        if (!LOCATIONS.contains(slot)) {
            throw BusinessException.badRequest("menu.invalid_location",
                "'" + location + "' is not a menu location");
        }
        CommerceContext context = CommerceContextHolder.find()
            .orElseThrow(() -> BusinessException.badRequest("context.unresolved",
                "No site could be resolved for this request"));

        return menus.menuAt(slot, scopeOf(context))
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private static ContentScope scopeOf(CommerceContext context) {
        return new ContentScope(
            context.storeCode(), context.websiteCode(), context.marketCode(),
            context.websiteId(), context.websiteMarketId(),
            context.country(), context.language());
    }
}
