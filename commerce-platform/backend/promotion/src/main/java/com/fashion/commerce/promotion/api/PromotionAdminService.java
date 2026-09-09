package com.fashion.commerce.promotion.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Authors promotions in the four mechanic shapes {@code PromotionRules} can
 * actually evaluate — {@link Mechanic} is deliberately not a JSON editor over
 * {@code promotion.conditions}/{@code actions}, because the schema accepts
 * shapes this platform cannot run and a form that allowed authoring them
 * would build unevaluable promotions with no warning until a customer's
 * coupon is refused at checkout.
 *
 * <p>The bigger, condition/action-definition-catalog rule builder the schema
 * also carries (BOGO, multi-buy, stepped, bundle, segment targeting) is a
 * separate, much larger project — this only ever writes the four shapes
 * {@code PromotionRules} understands.
 */
public interface PromotionAdminService {

    /**
     * @param minOrderValue null if the promotion has no minimum-order condition
     * @param percentOff null if this promotion does not discount by percentage
     * @param percentOffCap the "up to ₹X" cap on {@code percentOff}; ignored if percentOff is null
     * @param amountOff null if this promotion does not take a flat amount off
     * @param freeDelivery whether this promotion waives delivery
     */
    record Mechanic(BigDecimal minOrderValue, BigDecimal percentOff, BigDecimal percentOffCap,
                    BigDecimal amountOff, boolean freeDelivery) {}

    record PromotionDetails(String name, String description, String firedMessage,
                            String potentialMessage, int priority, Instant startAt, Instant endAt,
                            boolean excludeFromDisplay, List<UUID> storeIds, Mechanic mechanic) {}

    record PromotionSummary(UUID id, String code, String name, String status, int priority,
                            Instant startAt, Instant endAt) {}

    record PromotionDetailView(UUID id, String code, String name, String description,
                               String firedMessage, String potentialMessage, String status,
                               int priority, Instant startAt, Instant endAt,
                               boolean excludeFromDisplay, List<UUID> storeIds, Mechanic mechanic) {}

    List<PromotionSummary> listAll();

    /**
     * Every promotion with {@code storeId} in its {@link PromotionDetails#storeIds}
     * — the reverse of {@code find(code).storeIds()}, for a Store's own
     * "which promotions run here" view.
     */
    List<PromotionSummary> listByStore(UUID storeId);

    Optional<PromotionDetailView> find(String code);

    /** @throws com.fashion.commerce.shared.error.BusinessException if the code is already taken */
    PromotionSummary create(String code, PromotionDetails details);

    /**
     * Overwrites the rule directly — there is no separate draft copy. Editing a
     * promotion that is currently {@code PUBLISHED} or {@code INACTIVE} moves
     * it to {@code MODIFIED} and takes it out of evaluation until {@link
     * #publish(String)} is called again: silently changing what a live
     * promotion pays out, with no republish step, is the kind of surprise a
     * finance reconciliation finds weeks later.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException if no promotion has this code,
     *         it is archived, or the mechanic has no actions
     */
    void update(String code, PromotionDetails details);

    /**
     * Moves the promotion live and records a {@code promotion_version} row.
     * Valid from {@code UNPUBLISHED}, {@code MODIFIED} or {@code INACTIVE}.
     */
    void publish(String code, String publishedBy);

    /** {@code PUBLISHED} or {@code MODIFIED} -> {@code INACTIVE}: paused, not retired. */
    void deactivate(String code);

    /** Any non-archived status -> {@code ARCHIVED}. Terminal. */
    void archive(String code);
}
