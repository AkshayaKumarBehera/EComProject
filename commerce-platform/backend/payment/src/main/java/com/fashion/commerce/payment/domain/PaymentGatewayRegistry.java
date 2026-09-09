package com.fashion.commerce.payment.domain;

import com.fashion.commerce.payment.api.PaymentGateway;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Resolves a {@link PaymentGateway} by name — the multi-provider seam.
 *
 * <p>Every configured gateway is a normal Spring bean, and Spring hands this
 * class the whole {@code List<PaymentGateway>} rather than one. That is
 * deliberate: a legal entity can hold accounts at more than one aggregator
 * (see {@code merchant_account.gateway}), for success-rate routing and
 * failover, not merely as a replacement — so "which gateway" has to be a
 * question this asks per merchant account, not one Spring answers once at
 * startup by which single bean happens to exist.
 *
 * <p>{@link PaymentCommand} executes the operation once a gateway has been
 * resolved; this class only ever answers "which one" — the two concerns stay
 * apart so adding a routing rule never means touching how a command runs.
 */
@Component
class PaymentGatewayRegistry {

    private final Map<String, PaymentGateway> byName;

    PaymentGatewayRegistry(List<PaymentGateway> gateways) {
        this.byName = gateways.stream()
            .collect(Collectors.toUnmodifiableMap(
                gateway -> gateway.name().toLowerCase(java.util.Locale.ROOT), Function.identity()));
    }

    /**
     * @param gatewayName the {@code merchant_account.gateway} value that named
     *                    this gateway when the account was configured
     */
    PaymentGateway resolve(String gatewayName) {
        return tryResolve(gatewayName)
            .orElseThrow(() -> BusinessException.unprocessable("payment.gateway_unavailable",
                "No payment gateway named '%s' is configured".formatted(gatewayName)));
    }

    /**
     * The non-throwing form, for a caller trying a list of routing candidates
     * in order: a candidate account naming a gateway that isn't currently
     * enabled is simply skipped in favour of the next one, rather than
     * aborting the whole attempt the way a single-account lookup must.
     */
    Optional<PaymentGateway> tryResolve(String gatewayName) {
        return Optional.ofNullable(byName.get(lower(gatewayName)));
    }

    private static String lower(String name) {
        return name == null ? "" : name.toLowerCase(java.util.Locale.ROOT);
    }
}
