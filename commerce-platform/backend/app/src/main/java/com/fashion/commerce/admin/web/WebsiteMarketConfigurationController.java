package com.fashion.commerce.admin.web;

import com.fashion.commerce.admin.MarketOperationsService;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService.Assignment;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService.AssignmentView;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService.AvailableView;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService.ConfigurationKind;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService.PaymentOptionAssignment;
import com.fashion.commerce.store.api.WebsiteMarketConfigurationService.PaymentOptionView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * What a Market offers on one Website: its payment methods, delivery methods,
 * sourcing warehouses and promotions (§32).
 *
 * <p>Separate from {@code WebsiteMarketAdminController}, which edits the
 * WebsiteMarket record itself. These are relationship edits and carry no
 * {@code expectedVersion}: adding a payment method does not conflict with
 * someone else renaming the market, and making it do so would teach operators to
 * retry through a conflict they did not cause.
 *
 * <h2>Three states, not two</h2>
 *
 * The distinction the whole screen rests on, and the reason {@code DELETE} is a
 * separate verb rather than {@code PUT} with an empty list:
 *
 * <ul>
 *   <li><b>No override</b> ({@code DELETE}) — inherit whatever the Website
 *       offers, now and in future.</li>
 *   <li><b>An override with nothing enabled</b> ({@code PUT} with everything
 *       disabled) — this market deliberately offers none.</li>
 *   <li><b>An override</b> ({@code PUT}) — only these.</li>
 * </ul>
 *
 * <p>{@code PUT} with an empty list is therefore <em>not</em> the same as
 * {@code DELETE}, and neither is a way of expressing the other.
 */
@RestController
@RequestMapping("/admin/v1/websites/{websiteId}/markets/{websiteMarketId}/configuration")
class WebsiteMarketConfigurationController {

    private final WebsiteMarketConfigurationService configuration;
    private final MarketOperationsService operations;

    WebsiteMarketConfigurationController(WebsiteMarketConfigurationService configuration,
                                         MarketOperationsService operations) {
        this.configuration = configuration;
        this.operations = operations;
    }

    /**
     * @param assigned what this market offers. Empty with {@code inherited} true
     *        on every row means the website's set is in force.
     * @param available what the Website offers, so the screen can show what is
     *        being narrowed rather than only what survived the narrowing. An
     *        operator cannot decide what to switch off without seeing the
     *        options they are switching off.
     */
    record ConfigurationView(ConfigurationKind kind, List<AssignmentView> assigned,
                             List<AvailableView> available, boolean inherited) {}

    @GetMapping("/{kind}")
    ConfigurationView view(@PathVariable UUID websiteId, @PathVariable UUID websiteMarketId,
                           @PathVariable String kind) {
        return view(websiteId, websiteMarketId, parse(kind));
    }

    private ConfigurationView view(UUID websiteId, UUID websiteMarketId, ConfigurationKind kind) {
        List<AssignmentView> assigned = assigned(websiteId, websiteMarketId, kind);
        // Reported once at the top rather than left for the client to infer from
        // every row, because "inherited" is a property of the set, not of a row.
        boolean inherited = assigned.isEmpty() || assigned.stream().allMatch(AssignmentView::inherited);
        return new ConfigurationView(kind, assigned, available(websiteId, websiteMarketId, kind),
            inherited);
    }

    /** One requested assignment. Order is display order for methods, priority for promotions. */
    record AssignmentRequest(@NotNull UUID targetId, boolean enabled, int order) {}

    record SetConfigurationRequest(@NotNull List<@Valid AssignmentRequest> assignments) {}

    record PaymentOptionRequest(@NotBlank String method, boolean enabled, int order,
                                UUID merchantAccountId) {}
    record SetPaymentOptionsRequest(@NotNull List<@Valid PaymentOptionRequest> assignments) {}

    @GetMapping("/payment-options")
    List<PaymentOptionView> paymentOptions(@PathVariable UUID websiteId,
                                           @PathVariable UUID websiteMarketId) {
        return configuration.paymentOptions(websiteId, websiteMarketId);
    }

    @PutMapping("/payment-options")
    List<PaymentOptionView> setPaymentOptions(@PathVariable UUID websiteId,
                                              @PathVariable UUID websiteMarketId,
                                              @Valid @RequestBody SetPaymentOptionsRequest request) {
        operations.setPaymentOptions(websiteId, websiteMarketId, request.assignments().stream()
            .map(a -> new PaymentOptionAssignment(a.method(), a.enabled(), a.order(),
                a.merchantAccountId())).toList());
        return configuration.paymentOptions(websiteId, websiteMarketId);
    }

    @DeleteMapping("/payment-options")
    List<PaymentOptionView> resetPaymentOptions(@PathVariable UUID websiteId,
                                                @PathVariable UUID websiteMarketId) {
        operations.resetPaymentOptions(websiteId, websiteMarketId);
        return configuration.paymentOptions(websiteId, websiteMarketId);
    }

    /**
     * Replaces the override outright rather than patching it.
     *
     * <p>The screen edits a list, so it sends a list. A per-row PATCH would make
     * "switch these three off and that one on" three requests that can half-fail,
     * leaving a market offering a combination nobody chose.
     */
    @PutMapping("/{kind}")
    ConfigurationView set(@PathVariable UUID websiteId, @PathVariable UUID websiteMarketId,
                         @PathVariable("kind") String rawKind,
                         @Valid @RequestBody SetConfigurationRequest request) {
        ConfigurationKind kind = parse(rawKind);
        operations.setConfiguration(websiteId, websiteMarketId, kind,
            request.assignments().stream()
                .map(a -> new Assignment(a.targetId(), a.enabled(), a.order()))
                .toList());
        return view(websiteId, websiteMarketId, kind);
    }

    /**
     * Resets to the website's set — deletes the override, never copies it down.
     *
     * <p>Copying would render identically here and behave differently forever
     * after, because the market would silently stop tracking the website.
     */
    @DeleteMapping("/{kind}")
    ConfigurationView reset(@PathVariable UUID websiteId, @PathVariable UUID websiteMarketId,
                            @PathVariable("kind") String rawKind) {
        ConfigurationKind kind = parse(rawKind);
        operations.resetConfiguration(websiteId, websiteMarketId, kind);
        return view(websiteId, websiteMarketId, kind);
    }

    /**
     * Parsed here rather than bound straight to the enum.
     *
     * <p>Letting Spring convert the path variable turns an unknown kind into a
     * type-mismatch this application has no handler for, which reaches the
     * client as a 500 — an operator's typo reported as "the server broke". This
     * makes it a 400 that names the kinds that exist.
     */
    private static ConfigurationKind parse(String kind) {
        try {
            return ConfigurationKind.valueOf(kind.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            throw BusinessException.badRequest("configuration.unknown_kind",
                "'" + kind + "' is not a configuration kind. Expected one of: "
                    + Arrays.stream(ConfigurationKind.values()).map(Enum::name).toList());
        }
    }

    private List<AssignmentView> assigned(UUID websiteId, UUID websiteMarketId,
                                          ConfigurationKind kind) {
        return switch (kind) {
            case PAYMENT_METHOD -> configuration.paymentMethods(websiteId, websiteMarketId);
            case DELIVERY_METHOD -> configuration.deliveryMethods(websiteId, websiteMarketId);
            case WAREHOUSE -> configuration.warehouses(websiteId, websiteMarketId);
            case PROMOTION -> configuration.promotions(websiteId, websiteMarketId);
        };
    }

    private List<AvailableView> available(UUID websiteId, UUID websiteMarketId,
                                          ConfigurationKind kind) {
        return switch (kind) {
            case PAYMENT_METHOD -> configuration.availablePaymentMethods(websiteId, websiteMarketId);
            case DELIVERY_METHOD -> configuration.availableDeliveryMethods(websiteId, websiteMarketId);
            case WAREHOUSE -> configuration.availableWarehouses(websiteId, websiteMarketId);
            case PROMOTION -> configuration.availablePromotions(websiteId, websiteMarketId);
        };
    }
}
