package com.fashion.commerce.admin;

import com.fashion.commerce.promotion.api.PromotionAdminService;
import com.fashion.commerce.shared.security.CurrentStaff;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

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
}
