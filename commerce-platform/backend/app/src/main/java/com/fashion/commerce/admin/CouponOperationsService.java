package com.fashion.commerce.admin;

import com.fashion.commerce.promotion.api.CouponAdminService;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class CouponOperationsService {

    private final CouponAdminService coupons;
    private final StaffAudit audit;

    public CouponOperationsService(CouponAdminService coupons, StaffAudit audit) {
        this.coupons = coupons;
        this.audit = audit;
    }

    @Transactional
    public CouponAdminService.CouponView create(String code, CouponAdminService.CouponDetails details) {
        CouponAdminService.CouponView view = coupons.create(code, details);
        audit.record("COUPON_CREATED", "COUPON", code, Map.of());
        return view;
    }

    @Transactional
    public void update(String code, CouponAdminService.CouponDetails details) {
        coupons.update(code, details);
        audit.record("COUPON_UPDATED", "COUPON", code, Map.of());
    }

    @Transactional
    public void activate(String code) {
        coupons.activate(code);
        audit.record("COUPON_ACTIVATED", "COUPON", code, Map.of());
    }

    @Transactional
    public void deactivate(String code) {
        coupons.deactivate(code);
        audit.record("COUPON_DEACTIVATED", "COUPON", code, Map.of());
    }
}
