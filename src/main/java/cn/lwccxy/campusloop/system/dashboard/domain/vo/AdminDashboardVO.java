package cn.lwccxy.campusloop.system.dashboard.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AdminDashboardVO(
        long totalUsers,
        long activeUsers,
        long disabledUsers,
        long totalItems,
        long onSaleItems,
        long pendingItems,
        long totalOrders,
        long pendingPaymentOrders,
        long waitingHandoverOrders,
        long completedOrders,
        BigDecimal totalPaidAmount,
        BigDecimal refundedAmount,
        long pendingReports,
        long pendingCampusIdentities,
        long pendingRealIdentities,
        List<DailyTrade> dailyTrades) {
    public record DailyTrade(
            LocalDate date, long orders, BigDecimal paidAmount, long completedOrders) {}
}
