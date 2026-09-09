package com.fashion.commerce.admin;

import com.fashion.commerce.promotion.api.PromotionAdminService;
import com.fashion.commerce.promotion.api.PromotionAdminService.PromotionDetails;
import com.fashion.commerce.promotion.api.PromotionAdminService.PromotionDetailView;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.shared.security.CurrentStaff;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PromotionOperationsService {

    private final PromotionAdminService promotions;
    private final StaffAudit audit;

    public PromotionOperationsService(PromotionAdminService promotions, StaffAudit audit) {
        this.promotions = promotions;
        this.audit = audit;
    }

    @Transactional
    public PromotionAdminService.PromotionSummary create(String code, PromotionAdminService.PromotionDetails details) {
        PromotionAdminService.PromotionSummary summary = promotions.create(code, details);
        audit.record("PROMOTION_CREATED", "PROMOTION", code, Map.of());
        return summary;
    }

    @Transactional
    public void update(String code, PromotionAdminService.PromotionDetails details) {
        promotions.update(code, details);
        audit.record("PROMOTION_UPDATED", "PROMOTION", code, Map.of());
    }

    @Transactional
    public void publish(String code) {
        promotions.publish(code, CurrentStaff.require().email());
        audit.record("PROMOTION_PUBLISHED", "PROMOTION", code, Map.of());
    }

    @Transactional
    public void deactivate(String code) {
        promotions.deactivate(code);
        audit.record("PROMOTION_DEACTIVATED", "PROMOTION", code, Map.of());
    }

    @Transactional
    public void archive(String code) {
        promotions.archive(code);
        audit.record("PROMOTION_ARCHIVED", "PROMOTION", code, Map.of());
    }

    /**
     * Assigns a store to a promotion from the Store's own side — the reverse
     * of the promotion editor's own {@code storeIds} field. There is no
     * separate "membership" write path: this reads the promotion's full
     * details, adds the store, and calls {@link #update} exactly as the
     * promotion editor itself would, which means the same consequence
     * applies here too — editing a currently {@code PUBLISHED}/{@code
     * INACTIVE} promotion's store list takes it out of evaluation until it
     * is republished (see {@code PromotionAdminService.update}'s own
     * javadoc). Idempotent: assigning a store already on the list is a no-op.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 404 if no promotion has this code
     */
    @Transactional
    public void assignStore(String code, UUID storeId) {
        PromotionDetailView view = requireDetail(code);
        if (view.storeIds().contains(storeId)) return;
        List<UUID> storeIds = new ArrayList<>(view.storeIds());
        storeIds.add(storeId);
        promotions.update(code, detailsWithStores(view, storeIds));
        audit.record("PROMOTION_STORE_ASSIGNED", "PROMOTION", code, Map.of("storeId", storeId.toString()));
    }

    /** {@link #assignStore}'s own reasoning, in reverse. Idempotent: unassigning a store not on the list is a no-op. */
    @Transactional
    public void unassignStore(String code, UUID storeId) {
        PromotionDetailView view = requireDetail(code);
        if (!view.storeIds().contains(storeId)) return;
        List<UUID> storeIds = new ArrayList<>(view.storeIds());
        storeIds.remove(storeId);
        promotions.update(code, detailsWithStores(view, storeIds));
        audit.record("PROMOTION_STORE_UNASSIGNED", "PROMOTION", code, Map.of("storeId", storeId.toString()));
    }

    private PromotionDetailView requireDetail(String code) {
        return promotions.find(code).orElseThrow(() -> BusinessException.notFound("Promotion", code));
    }

    private PromotionDetails detailsWithStores(PromotionDetailView view, List<UUID> storeIds) {
        return new PromotionDetails(view.name(), view.description(), view.firedMessage(),
            view.potentialMessage(), view.priority(), view.startAt(), view.endAt(),
            view.excludeFromDisplay(), storeIds, view.mechanic());
    }
}
