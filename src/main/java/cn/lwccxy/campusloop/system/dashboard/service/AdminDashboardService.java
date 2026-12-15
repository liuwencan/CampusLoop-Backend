package cn.lwccxy.campusloop.system.dashboard.service;

import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.system.dashboard.domain.vo.AdminDashboardVO;
import cn.lwccxy.campusloop.system.dashboard.domain.vo.TradeStatisticsVO;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AdminDashboardService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AdminDashboardVO overview(LocalDate start, LocalDate end) {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        LocalDate from = start == null ? today.minusDays(6) : start;
        LocalDate to = end == null ? today : end;
        validateRange(from, to);
        Map<String, Object> u =
                jdbc.queryForMap(
                        "SELECT COUNT(*) total, COALESCE(SUM(account_status='ACTIVE'),0) active,"
                                + " COALESCE(SUM(account_status='DISABLED'),0) disabled FROM sys_user");
        Map<String, Object> i =
                jdbc.queryForMap(
                        "SELECT COUNT(*) total, COALESCE(SUM(status='ON_SALE'),0) on_sale,"
                            + " COALESCE(SUM(status='PENDING_REVIEW'),0) pending FROM trade_item");
        Map<String, Object> o =
                jdbc.queryForMap(
                        "SELECT COUNT(*) total, COALESCE(SUM(order_status='PENDING_PAYMENT'),0)"
                            + " pending_payment, COALESCE(SUM(order_status='WAITING_HANDOVER'),0)"
                            + " waiting, COALESCE(SUM(order_status='COMPLETED'),0) completed,"
                            + " COALESCE(SUM(CASE WHEN payment_status='PAID' THEN order_amount ELSE"
                            + " 0 END),0) paid, COALESCE(SUM(CASE WHEN refund_status='SUCCESS' THEN"
                            + " order_amount ELSE 0 END),0) refunded FROM trade_order");
        List<AdminDashboardVO.DailyTrade> completeTrend =
                statistics(from, to).days().stream()
                        .map(
                                d ->
                                        new AdminDashboardVO.DailyTrade(
                                                d.date(),
                                                d.createdOrders(),
                                                d.paidAmount(),
                                                d.completedOrders()))
                        .toList();
        long reports =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM user_report WHERE status='PENDING'", Long.class);
        long campusPending =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM campus_identity_verification WHERE status='PENDING'",
                        Long.class);
        long identityPending =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM user_identity_verification WHERE status='PENDING'",
                        Long.class);
        return new AdminDashboardVO(
                n(u, "total"),
                n(u, "active"),
                n(u, "disabled"),
                n(i, "total"),
                n(i, "on_sale"),
                n(i, "pending"),
                n(o, "total"),
                n(o, "pending_payment"),
                n(o, "waiting"),
                n(o, "completed"),
                decimal(o, "paid"),
                decimal(o, "refunded"),
                reports,
                campusPending,
                identityPending,
                List.copyOf(completeTrend));
    }

    /** 每项指标按自己的事件时间统计，避免将今日支付计入昨日下单。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TradeStatisticsVO statistics(LocalDate start, LocalDate end) {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        LocalDate from = start == null ? today.minusDays(6) : start;
        LocalDate to = end == null ? today : end;
        validateRange(from, to);
        var created = aggregate("created_at", "1=1", from, to);
        var paid = aggregate("paid_at", "payment_status='PAID'", from, to);
        var completed = aggregate("completed_at", "order_status='COMPLETED'", from, to);
        var refunded = aggregate("refunded_at", "refund_status='SUCCESS'", from, to);
        List<TradeStatisticsVO.Day> days = new ArrayList<>();
        long createdCount = 0, paidCount = 0, completedCount = 0, refundedCount = 0;
        BigDecimal paidAmount = BigDecimal.ZERO,
                completedAmount = BigDecimal.ZERO,
                refundedAmount = BigDecimal.ZERO;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            Metric c = created.getOrDefault(d, Metric.ZERO),
                    p = paid.getOrDefault(d, Metric.ZERO),
                    f = completed.getOrDefault(d, Metric.ZERO),
                    r = refunded.getOrDefault(d, Metric.ZERO);
            days.add(
                    new TradeStatisticsVO.Day(
                            d,
                            c.count(),
                            p.count(),
                            p.amount(),
                            f.count(),
                            f.amount(),
                            r.count(),
                            r.amount()));
            createdCount += c.count();
            paidCount += p.count();
            completedCount += f.count();
            refundedCount += r.count();
            paidAmount = paidAmount.add(p.amount());
            completedAmount = completedAmount.add(f.amount());
            refundedAmount = refundedAmount.add(r.amount());
        }
        return new TradeStatisticsVO(
                from,
                to,
                createdCount,
                paidCount,
                paidAmount,
                completedCount,
                completedAmount,
                refundedCount,
                refundedAmount,
                paidAmount.subtract(refundedAmount),
                List.copyOf(days));
    }

    private record Metric(long count, BigDecimal amount) {
        static final Metric ZERO = new Metric(0, BigDecimal.ZERO);
    }

    // column 和 predicate 仅由上面固定调用提供，用户输入全部使用绑定参数。
    private Map<LocalDate, Metric> aggregate(
            String column, String predicate, LocalDate from, LocalDate to) {
        Map<LocalDate, Metric> result = new HashMap<>();
        jdbc.query(
                "SELECT DATE("
                        + column
                        + ") AS stat_date, COUNT(*) total, COALESCE(SUM(order_amount),0) amount"
                        + " FROM trade_order WHERE "
                        + predicate
                        + " AND "
                        + column
                        + " >= ? AND "
                        + column
                        + " < ? GROUP BY DATE("
                        + column
                        + ")",
                (org.springframework.jdbc.core.RowCallbackHandler)
                        rs ->
                                result.put(
                                        rs.getDate("stat_date").toLocalDate(),
                                        new Metric(
                                                rs.getLong("total"), rs.getBigDecimal("amount"))),
                Date.valueOf(from),
                Date.valueOf(to.plusDays(1)));
        return result;
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from.getYear() < 1000
                || to.getYear() > 9999
                || to.equals(LocalDate.of(9999, 12, 31))
                || from.isAfter(to)
                || java.time.temporal.ChronoUnit.DAYS.between(from, to) > 365)
            throw new BizException("INVALID_ARGUMENT", "日期范围无效或超过366天");
    }

    private long n(Map<String, Object> m, String k) {
        return ((Number) m.get(k)).longValue();
    }

    private BigDecimal decimal(Map<String, Object> m, String k) {
        return (BigDecimal) m.get(k);
    }
}
