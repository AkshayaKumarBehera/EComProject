package com.fashion.commerce.occ.web;

import com.fashion.commerce.occ.OccCartResolver;
import com.fashion.commerce.occ.OccProductMapper;
import com.fashion.commerce.sales.api.CartDirectory;
import com.fashion.commerce.sales.api.CartService;
import com.fashion.commerce.sales.api.CartView;
import com.fashion.commerce.sales.api.CheckoutOptionsService;
import com.fashion.commerce.sales.api.DeliveryOption;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.store.StoreDirectory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Which delivery mode a cart uses, and which it may use. Sections 3.5.1–3.5.4.
 */
@RestController
@RequestMapping("/occ/v2/{baseSiteId}/users/{userId}/carts/{cartId}")
class OccCartDeliveryModeController {

    private final CartService carts;
    private final CheckoutOptionsService options;
    private final OccCartResolver resolver;
    private final StoreDirectory stores;
    private final JdbcTemplate jdbc;

    OccCartDeliveryModeController(CartService carts, CheckoutOptionsService options,
                                  OccCartResolver resolver, StoreDirectory stores,
                                  JdbcTemplate jdbc) {
        this.carts = carts;
        this.options = options;
        this.resolver = resolver;
        this.stores = stores;
        this.jdbc = jdbc;
    }

    // ----------------------------------------------------------------- 3.5.1

    @GetMapping("/deliverymode")
    OccDtos.DeliveryMode selected(@PathVariable String baseSiteId, @PathVariable String userId,
                                  @PathVariable String cartId,
                                  @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartDirectory.CartRef ref = resolver.resolve(userId, cartId, requireSite(baseSiteId));
        CartView cart = carts.get(ref.id());

        if (cart.deliveryModeCode() == null) {
            // Nothing is selected. A 200 carrying an empty object would be
            // indistinguishable from a mode with no name, and OOTB clients
            // branch on the 404 to decide whether to prompt.
            throw BusinessException.notFound("DeliveryMode", "none selected on this cart");
        }
        return quoted(cart, cart.deliveryModeCode());
    }

    // ----------------------------------------------------------------- 3.5.2

    @PutMapping("/deliverymode")
    @ResponseStatus(HttpStatus.OK)
    void set(@PathVariable String baseSiteId, @PathVariable String userId,
             @PathVariable String cartId, @RequestParam String deliveryModeId) {
        CartDirectory.CartRef ref = resolver.resolve(userId, cartId, requireSite(baseSiteId));

        // Refused unless this store actually offers the mode. Without the check
        // a cart can be pointed at a mode that prices at zero because no
        // delivery_cost row exists for it, which is free shipping by accident.
        if (options.deliveryOptions(ref.id()).stream()
                .noneMatch(o -> o.code().equalsIgnoreCase(deliveryModeId))) {
            throw BusinessException.notFound("DeliveryMode", deliveryModeId);
        }
        carts.setDeliveryMode(ref.id(), deliveryModeId);
    }

    // ----------------------------------------------------------------- 3.5.3

    @DeleteMapping("/deliverymode")
    @ResponseStatus(HttpStatus.OK)
    void clear(@PathVariable String baseSiteId, @PathVariable String userId,
               @PathVariable String cartId) {
        CartDirectory.CartRef ref = resolver.resolve(userId, cartId, requireSite(baseSiteId));
        carts.setDeliveryMode(ref.id(), null);
    }

    // ----------------------------------------------------------------- 3.5.4

    /**
     * Every mode available for this cart's delivery address.
     *
     * <p>Per the contract, an empty list when no address is set — not an error.
     * A client asking what the options are before the customer has said where
     * the parcel goes has asked a question that has no answer yet.
     */
    @GetMapping("/deliverymodes")
    OccDtos.DeliveryModeList available(@PathVariable String baseSiteId,
                                       @PathVariable String userId,
                                       @PathVariable String cartId,
                                       @RequestParam(defaultValue = "DEFAULT") String fields) {
        CartDirectory.CartRef ref = resolver.resolve(userId, cartId, requireSite(baseSiteId));
        if (ref.deliveryAddressId() == null) {
            return new OccDtos.DeliveryModeList(List.of());
        }

        CartView cart = carts.get(ref.id());
        return new OccDtos.DeliveryModeList(options.deliveryOptions(ref.id()).stream()
            .map(option -> describe(option, cart.currency()))
            .toList());
    }

    // ---------------------------------------------------------------- detail

    private OccDtos.DeliveryMode quoted(CartView cart, String code) {
        return options.deliveryOptions(cart.id()).stream()
            .filter(o -> o.code().equalsIgnoreCase(code)).findFirst()
            .map(o -> describe(o, cart.currency()))
            // Selected on the cart but no longer offered by the store. Still
            // reported, because the cart genuinely holds it and hiding that
            // makes the checkout screen disagree with the total being charged.
            .orElseGet(() -> new OccDtos.DeliveryMode(code, name(code), description(code),
                OccCartMapper.price(cart.deliveryCost(), cart.currency())));
    }

    private OccDtos.DeliveryMode describe(DeliveryOption option, String currency) {
        return new OccDtos.DeliveryMode(option.code(), name(option.code()),
            description(option.code()),
            new OccDtos.Price(currency, option.cost(), "BUY",
                OccProductMapper.formatted(option.cost()), null, null));
    }

    private String name(String code) {
        return translation(code, "name");
    }

    private String description(String code) {
        return translation(code, "description");
    }

    private String translation(String code, String column) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            SELECT t.%s AS value FROM delivery_mode dm
              JOIN delivery_mode_translation t ON t.delivery_mode_id = dm.id
             WHERE dm.code = ?
             ORDER BY CASE WHEN t.locale = 'en-IN' THEN 0 ELSE 1 END
             LIMIT 1
            """.formatted(column), code);
        return rows.isEmpty() ? code : (String) rows.getFirst().get("value");
    }

    private UUID requireSite(String baseSiteId) {
        return stores.idForCode(baseSiteId)
            .orElseThrow(() -> BusinessException.notFound("BaseSite", baseSiteId));
    }
}
