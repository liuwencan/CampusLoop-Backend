package cn.lwccxy.campusloop.system.dashboard.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record TradeStatisticsVO(
        LocalDate startDate,
        LocalDate endDate,
        long createdOrders,
        long paidOrders,
        BigDecimal paidAmount,
        long completedOrders,
        BigDecimal completedAmount,
        long refundedOrders,
        BigDecimal refundedAmount,
        BigDecimal netPaidAmount,
        List<Day> days) {
    public record Day(
            LocalDate date,
            long createdOrders,
            long paidOrders,
            BigDecimal paidAmount,
            long completedOrders,
            BigDecimal completedAmount,
            long refundedOrders,
            BigDecimal refundedAmount) {}
}
