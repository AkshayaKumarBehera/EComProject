package com.fashion.commerce.sales.domain;
import com.fashion.commerce.delivery.api.DeliveryDirectory;

import com.fashion.commerce.delivery.api.DeliveryOption;

import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.sales.persistence.CartRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
class DefaultCheckoutOptionsService implements CheckoutOptionsService {

    private final CartRepository carts;
    private final DeliveryDirectory delivery;

    DefaultCheckoutOptionsService(CartRepository carts, DeliveryDirectory delivery) {
        this.carts = carts;
        this.delivery = delivery;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeliveryOption> deliveryOptions(UUID cartId) {
        Cart cart = require(cartId);
        BigDecimal subtotal = cart.getSubtotal();
        Map<String, BigDecimal> baseCosts = delivery.baseCosts(cart.getStoreId(), cart.getCurrency());
        Map<String, Integer> leadTimes = delivery.leadTimes();

        return delivery.applicableRungs(cart.getStoreId(), cart.getCurrency(), subtotal).stream()
            .map(rung -> {
                boolean free = rung.cost().signum() == 0;
                // Only worth computing when they are currently paying: telling a
                // customer who already has free delivery to spend more is noise.
                BigDecimal toFree = free ? null
                    : delivery.nextFreeThreshold(cart.getStoreId(), cart.getCurrency(),
                            rung.modeCode(), subtotal)
                        .map(threshold -> threshold.subtract(subtotal))
                        .orElse(null);
                // Quoted from the server clock rather than the browser's: the
                // arrival date is a promise the business makes, and a device
                // with a wrong date must not be able to change it.
                int leadTime = leadTimes.getOrDefault(rung.modeCode(), 5);
                return new DeliveryOption(rung.modeCode(), rung.cost(), free, toFree,
                    baseCosts.getOrDefault(rung.modeCode(), rung.cost()),
                    leadTime, workingDaysFromNow(leadTime));
            })
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentMethodOption> paymentOptions(UUID cartId) {
        Cart cart = require(cartId);
        var policy = delivery.codPolicy(cart.getStoreId());

        String codUnavailable = null;
        if (!policy.enabled()) {
            codUnavailable = "Cash on delivery is not offered by this store";
        } else if (policy.maxOrderValue() != null
                && cart.getSubtotal().compareTo(policy.maxOrderValue()) > 0) {
            codUnavailable = "Cash on delivery is not available above %s"
                .formatted(policy.maxOrderValue());
        }

        return List.of(
            new PaymentMethodOption("PREPAID", BigDecimal.ZERO, true, null),
            // Returned even when unavailable, with the reason: a silently missing
            // COD option is the single most common support question in Indian
            // checkout, and an explanation costs nothing.
            new PaymentMethodOption("COD", policy.surcharge(),
                codUnavailable == null, codUnavailable));
    }

    /** Weekends are not dispatch days, so a 5-day promise is not 5 calendar days. */
    private static LocalDate workingDaysFromNow(int workingDays) {
        LocalDate date = LocalDate.now();
        for (int added = 0; added < workingDays; ) {
            date = date.plusDays(1);
            switch (date.getDayOfWeek()) {
                case SATURDAY, SUNDAY -> { }
                default -> added++;
            }
        }
        return date;
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.fashion.commerce.delivery.api.DeliveryMode> deliveryModesFor(UUID storeId) {
        return delivery.storeModes(storeId);
    }

    private Cart require(UUID cartId) {
        return carts.findById(cartId)
            .orElseThrow(() -> BusinessException.notFound("Cart", cartId));
    }
}
