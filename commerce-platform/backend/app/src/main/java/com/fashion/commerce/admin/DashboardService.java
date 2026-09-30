package com.fashion.commerce.admin;

import com.fashion.commerce.promotion.api.CouponAdminService;
import com.fashion.commerce.promotion.api.PromotionAdminService;
import com.fashion.commerce.inventory.api.InventoryService;
import com.fashion.commerce.sales.api.CartDirectory;
import com.fashion.commerce.sales.api.OrderQueryService;
import com.fashion.commerce.sales.api.ReturnService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * A handful of real, cheaply-computed operational metrics for the backoffice
 * home page — not a reporting engine. Every prior admin screen in this
 * platform is a worklist you have to already know to visit; this is the one
 * screen that tells a staff member where to look first.
 */
@Service
public class DashboardService {

    // Every store on this platform defaults to Asia/Kolkata (see Store.timezone),
    // and this summary is deliberately cross-store like the Orders/Customers
    // admin screens already are — there is no single store to ask.
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Duration ABANDONED_CART_THRESHOLD = Duration.ofHours(24);

    private final OrderQueryService orders;
    private final ReturnService returns;
    private final InventoryService inventory;
    private final CartDirectory carts;
    private final PromotionAdminService promotions;
    private final CouponAdminService coupons;

    public DashboardService(OrderQueryService orders, ReturnService returns, InventoryService inventory,
                            CartDirectory carts, PromotionAdminService promotions, CouponAdminService coupons) {
        this.orders = orders;
        this.returns = returns;
        this.inventory = inventory;
        this.carts = carts;
        this.promotions = promotions;
        this.coupons = coupons;
    }

    /**
     * @param revenue one figure per currency, never a total across them.
     *        Summing ₹2,999 and $35.99 gives 3,034.99, which is not an amount of
     *        anything — and putting either symbol in front of it states a price
     *        that was never charged. A reporting currency would need a rate and
     *        a decision about which rate; until then the list is the truth.
     */
    public record Window(long orderCount,
                         List<OrderQueryService.CurrencyRevenue> revenue) {}

    public record DashboardSummary(Window today, Window last7Days, long ordersAwaitingFulfilment,
                                   long returnsAwaitingInspection, long lowStockAlerts,
                                   long abandonedCarts, long activePromotions, long activeCoupons) {}

    @Transactional(readOnly = true)
    public DashboardSummary summary() {
        Instant todayStart = LocalDate.now(IST).atStartOfDay(IST).toInstant();
        Instant weekStart = LocalDate.now(IST).minusDays(6).atStartOfDay(IST).toInstant();

        OrderQueryService.OrderStats today = orders.statsSince(todayStart);
        OrderQueryService.OrderStats week = orders.statsSince(weekStart);

        long activePromotions = promotions.listAll().stream()
            .filter(p -> "PUBLISHED".equals(p.status())).count();
        long activeCoupons = coupons.listAll().stream()
            .filter(CouponAdminService.CouponView::active).count();
        long abandonedCarts = carts.abandoned(ABANDONED_CART_THRESHOLD, 0, 1).totalCount();

        return new DashboardSummary(
            new Window(today.orderCount(), today.revenue()),
            new Window(week.orderCount(), week.revenue()),
            orders.countAwaitingFulfilment(),
            returns.countAwaitingInspection(),
            inventory.countLowStock(),
            abandonedCarts,
            activePromotions,
            activeCoupons);
    }
}
