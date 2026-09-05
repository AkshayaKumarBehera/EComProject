package com.fashion.commerce.promotion.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * The subset of the authored rule language this platform can actually evaluate.
 *
 * <p>{@code promotion.conditions} and {@code promotion.actions} are open JSONB —
 * the schema anticipates a full rule engine that does not exist yet. Rather than
 * pretend to run arbitrary rules, this understands four shapes and is explicit
 * about the rest:
 *
 * <ul>
 *   <li>condition {@code MIN_ORDER_VALUE} — {@code {"amount": 999}}</li>
 *   <li>action {@code PERCENTAGE_OFF_ORDER} — {@code {"percent": 10, "maxDiscount": 500}}</li>
 *   <li>action {@code AMOUNT_OFF_ORDER} — {@code {"amount": 200}}</li>
 *   <li>action {@code FREE_DELIVERY} — no parameters</li>
 * </ul>
 *
 * <p>Anything else makes the promotion <em>unevaluable</em>, and a coupon whose
 * promotion is unevaluable is refused when the customer types it. That is the
 * important decision in this class: the alternative is accepting the code,
 * discounting nothing, and letting the customer discover it at the payment
 * screen — which reads as the shop reneging rather than as a limitation.
 */
public final class PromotionRules {

    private PromotionRules() {
    }

    public record Outcome(BigDecimal amount, boolean freeDelivery) {}

    /** Whether every condition and action in this promotion is one we implement. */
    public static boolean isEvaluable(JsonNode conditions, JsonNode actions) {
        if (actions == null || !actions.isArray() || actions.isEmpty()) return false;
        for (JsonNode action : actions) {
            if (!List.of("PERCENTAGE_OFF_ORDER", "AMOUNT_OFF_ORDER", "FREE_DELIVERY")
                    .contains(type(action))) {
                return false;
            }
        }
        if (conditions != null && conditions.isArray()) {
            for (JsonNode condition : conditions) {
                if (!"MIN_ORDER_VALUE".equals(type(condition))) return false;
            }
        }
        return true;
    }

    /** Whether the cart currently satisfies the promotion's conditions. */
    public static boolean qualifies(JsonNode conditions, BigDecimal orderValue) {
        if (conditions == null || !conditions.isArray()) return true;
        for (JsonNode condition : conditions) {
            if ("MIN_ORDER_VALUE".equals(type(condition))) {
                BigDecimal minimum = decimal(condition, "amount");
                if (minimum != null && orderValue.compareTo(minimum) < 0) return false;
            }
        }
        return true;
    }

    /**
     * What the promotion takes off, given the order value.
     *
     * <p>The discount is capped at the order value: a ₹500-off voucher on a ₹300
     * cart takes ₹300, never ₹500. Without the cap the grand total goes negative
     * and the customer is owed money by the checkout.
     */
    public static Outcome apply(JsonNode actions, BigDecimal orderValue) {
        BigDecimal total = BigDecimal.ZERO;
        boolean freeDelivery = false;

        for (JsonNode action : actions) {
            switch (type(action)) {
                case "PERCENTAGE_OFF_ORDER" -> {
                    BigDecimal percent = decimal(action, "percent");
                    if (percent == null) break;
                    BigDecimal off = orderValue.multiply(percent)
                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                    BigDecimal cap = decimal(action, "maxDiscount");
                    // "10% off, up to ₹500" is the common Indian construction, and
                    // without the cap a large cart gives away far more than intended.
                    if (cap != null && off.compareTo(cap) > 0) off = cap;
                    total = total.add(off);
                }
                case "AMOUNT_OFF_ORDER" -> {
                    BigDecimal off = decimal(action, "amount");
                    if (off != null) total = total.add(off);
                }
                case "FREE_DELIVERY" -> freeDelivery = true;
                default -> throw BusinessException.unprocessable("promotion.unsupported_action",
                    "This promotion cannot be evaluated");
            }
        }

        if (total.compareTo(orderValue) > 0) total = orderValue;
        return new Outcome(total.setScale(2, RoundingMode.HALF_UP), freeDelivery);
    }

    private static String type(JsonNode node) {
        JsonNode type = node == null ? null : node.get("type");
        return type == null ? "" : type.asText();
    }

    private static BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || !value.isNumber() ? null : value.decimalValue();
    }
}
