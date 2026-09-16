package com.fashion.commerce.sales.domain.dispatch;

import com.fashion.commerce.sales.api.FulfilmentDispatcher;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Resolves a {@link FulfilmentDispatcher} by fulfilment mode — the
 * multi-source seam, and the exact shape {@code PaymentGatewayRegistry}
 * already uses for gateways.
 *
 * <p>Spring hands this the whole {@code List<FulfilmentDispatcher>} rather
 * than one, because "which source" is a per-warehouse question answered at
 * dispatch time, not one Spring can answer once at startup: the same
 * deployment ships from owned DCs, 3PL sites and vendors simultaneously.
 */
@Component
public class FulfilmentDispatcherRegistry {

    private final Map<String, FulfilmentDispatcher> byMode;

    FulfilmentDispatcherRegistry(List<FulfilmentDispatcher> dispatchers) {
        this.byMode = dispatchers.stream().collect(Collectors.toUnmodifiableMap(
            dispatcher -> dispatcher.mode().toUpperCase(Locale.ROOT), Function.identity()));
    }

    /**
     * @param mode a {@code warehouse.fulfilment_mode} value
     * @throws BusinessException 422 if no dispatcher serves it — which can only
     *         happen if the column gained a value no adapter was written for
     */
    public FulfilmentDispatcher resolve(String mode) {
        FulfilmentDispatcher dispatcher = byMode.get(mode == null ? "" : mode.toUpperCase(Locale.ROOT));
        if (dispatcher == null) {
            throw BusinessException.unprocessable("fulfilment.mode_unsupported",
                "No dispatcher is configured for fulfilment mode '%s'".formatted(mode));
        }
        return dispatcher;
    }
}
