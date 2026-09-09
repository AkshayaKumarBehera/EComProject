package com.fashion.commerce.admin.web;

import com.fashion.commerce.promotion.api.CouponAdminService;
import com.fashion.commerce.sales.api.OrderQueryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Read-only, date-ranged reports over data this platform already writes for
 * other reasons — no new write path, no new tables. Deliberately not a
 * reporting engine: three reports, each answering one concrete question a
 * merchandiser or finance operator actually asks.
 */
@RestController
@RequestMapping("/admin/v1/reports")
class ReportsAdminController {

    // Every store on this platform defaults to Asia/Kolkata (see
    // Store.timezone) and these reports are cross-store, same reasoning as
    // DashboardService's own day-boundary choice.
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final OrderQueryService orders;
    private final CouponAdminService coupons;

    ReportsAdminController(OrderQueryService orders, CouponAdminService coupons) {
        this.orders = orders;
        this.coupons = coupons;
    }

    @GetMapping("/sales")
    OrderQueryService.SalesReport sales(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return orders.salesReport(startOf(from), endOf(to));
    }

    @GetMapping("/best-sellers")
    List<OrderQueryService.BestSeller> bestSellers(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "20") int limit) {
        return orders.bestSellers(startOf(from), endOf(to), limit);
    }

    @GetMapping("/coupon-redemptions")
    List<CouponAdminService.RedemptionRow> couponRedemptions(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return coupons.redemptionReport(startOf(from), endOf(to));
    }

    private Instant startOf(LocalDate date) {
        return date.atStartOfDay(IST).toInstant();
    }

    /** The end of the range is inclusive from the caller's point of view, so this is the start of the day after. */
    private Instant endOf(LocalDate date) {
        return date.plusDays(1).atStartOfDay(IST).toInstant();
    }
}
