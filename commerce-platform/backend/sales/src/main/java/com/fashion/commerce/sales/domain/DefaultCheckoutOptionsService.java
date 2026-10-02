package com.fashion.commerce.sales.domain;
import com.fashion.commerce.delivery.api.DeliveryDirectory;

import com.fashion.commerce.delivery.api.DeliveryOption;

import com.fashion.commerce.sales.api.*;
import com.fashion.commerce.sales.persistence.CartRepository;
import com.fashion.commerce.shared.context.CommerceContext;
import com.fashion.commerce.store.api.PaymentEligibilityService;
import com.fashion.commerce.store.api.PaymentEligibilityService.PaymentOption;
import com.fashion.commerce.shared.context.CommerceContextHolder;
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
    private final PaymentEligibilityService paymentEligibility;

    DefaultCheckoutOptionsService(CartRepository carts, DeliveryDirectory delivery,
                                  PaymentEligibilityService paymentEligibility) {
        this.carts = carts;
        this.delivery = delivery;
        this.paymentEligibility = paymentEligibility;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeliveryOption> deliveryOptions(UUID cartId) {
        Cart cart = require(cartId);
        BigDecimal subtotal = cart.getSubtotal();
        Map<String, BigDecimal> baseCosts = delivery.baseCosts(cart.getStoreId(), cart.getCurrency(),
            cart.getCountry());
        Map<String, Integer> leadTimes = delivery.leadTimes();

        return delivery.applicableRungs(cart.getStoreId(), cart.getCurrency(), subtotal,
                cart.getWebsiteMarketId(), cart.getCountry()).stream()
            .map(rung -> {
                boolean free = rung.cost().signum() == 0;
                // Only worth computing when they are currently paying: telling a
                // customer who already has free delivery to spend more is noise.
                BigDecimal toFree = free ? null
                    : delivery.nextFreeThreshold(cart.getStoreId(), cart.getCurrency(),
                            rung.modeCode(), subtotal, cart.getCountry())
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
        var policy = delivery.codPolicy(cart.getStoreId(), cart.getCurrency(), cart.getCountry());

        // The same source the write path enforces against. Rendering one list
        // and validating against another is how a checkout offers a method that
        // is then refused on submit.
        List<PaymentOption> offered = paymentEligibility.availableFor(
            cart.getStoreId(), cart.getWebsiteId(), cart.getWebsiteMarketId());

        return offered.stream().map(option -> {
            if (!"COD".equals(option.method())) {
                return new PaymentMethodOption(option.method(), BigDecimal.ZERO, true, null);
            }
            // COD's cap depends on this basket, which is why it is applied here
            // rather than in the market's own eligibility: the market offers COD,
            // this particular cart is simply too expensive for it.
            String unavailable = policy.reason();
            if (!policy.enabled()) {
                // Abroad or in another currency: listed with the reason, with no
                // surcharge — the home-currency figure would be shown as if it
                // were in this cart's currency.
                return new PaymentMethodOption("COD", BigDecimal.ZERO, false, unavailable);
            }
            if (policy.maxOrderValue() != null
                    && cart.getSubtotal().compareTo(policy.maxOrderValue()) > 0) {
                unavailable = "Cash on delivery is not available above %s"
                    .formatted(policy.maxOrderValueLabel());
            }
            // Returned even when unavailable, with the reason: a silently missing
            // COD option is the single most common support question in Indian
            // checkout, and an explanation costs nothing.
            return new PaymentMethodOption("COD", policy.surcharge(),
                unavailable == null, unavailable);
        }).toList();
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
        // The market from the request, because there is no cart here to read it
        // from. Null when the caller resolved no market — a pre-market client —
        // and the store's full set is then the right answer.
        var context = CommerceContextHolder.find();
        return delivery.storeModes(storeId,
            context.map(CommerceContext::websiteMarketId).orElse(null),
            context.map(CommerceContext::country).orElse(null));
    }

    private Cart require(UUID cartId) {
        return carts.findById(cartId)
            .orElseThrow(() -> BusinessException.notFound("Cart", cartId));
    }
}
