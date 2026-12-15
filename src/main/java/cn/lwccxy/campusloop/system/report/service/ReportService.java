package cn.lwccxy.campusloop.system.report.service;

import org.springframework.context.ApplicationEventPublisher;
import cn.lwccxy.campusloop.business.notice.NoticeEvents;
import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;
import cn.lwccxy.campusloop.business.identity.mapper.SysUserMapper;
import cn.lwccxy.campusloop.business.item.mapper.TradeItemMapper;
import cn.lwccxy.campusloop.business.trade.mapper.TradeOrderMapper;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.response.PageResponse;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import cn.lwccxy.campusloop.system.common.*;
import cn.lwccxy.campusloop.system.report.domain.dto.*;
import cn.lwccxy.campusloop.system.report.domain.entity.UserReport;
import cn.lwccxy.campusloop.system.report.domain.vo.ReportVO;
import cn.lwccxy.campusloop.system.report.mapper.UserReportMapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReportService {
    public enum TargetType {
        ITEM,
        USER,
        ORDER
    }

    public enum Status {
        PENDING,
        RESOLVED,
        REJECTED
    }

    private final ApplicationEventPublisher events;
    private final UserReportMapper reports;
    private final SysUserMapper users;
    private final TradeItemMapper items;
    private final TradeOrderMapper orders;
    private final CurrentUserContext current;
    private final AuditLogService audit;

    @Transactional
    public ReportVO create(ReportCreateRequest request) {
        long reporter = current.requireUserId();
        // 当前读并串行化同一举报人的提交，防止重复举报在并发下同时通过检查。
        var user =
                users.selectOne(
                        new LambdaQueryWrapper<SysUser>()
                                .eq(SysUser::getId, reporter)
                                .last("FOR UPDATE"));
        if (user == null || !"ACTIVE".equals(user.getAccountStatus()))
            throw new BizException("AUTH_FORBIDDEN", "账号不可提交举报");
        String type = AdminSupport.enumFilter(TargetType.class, request.targetType());
        if (type == null || request.targetId() == null || request.targetId() <= 0)
            throw new BizException("INVALID_ARGUMENT", "举报目标无效");
        String reason = AdminSupport.reason(request.reason());
        validateTarget(type, request.targetId(), reporter);
        if (!reports.selectList(
                        new LambdaQueryWrapper<UserReport>()
                                .eq(UserReport::getReporterId, reporter)
                                .eq(UserReport::getTargetType, type)
                                .eq(UserReport::getTargetId, request.targetId())
                                .eq(UserReport::getStatus, "PENDING")
                                .last("FOR UPDATE"))
                .isEmpty()) throw AdminSupport.conflict("该目标已有待处理举报，请勿重复提交");
        UserReport report = new UserReport();
        report.setReporterId(reporter);
        report.setTargetType(type);
        report.setTargetId(request.targetId());
        report.setReason(reason);
        report.setStatus("PENDING");
        report.setVersion(0);
        report.setCreatedAt(AdminSupport.now());
        report.setUpdatedAt(report.getCreatedAt());
        if (reports.insert(report) != 1) throw AdminSupport.conflict("举报提交失败");
        return ReportVO.from(report);
    }

    public PageResponse<ReportVO> page(ReportQuery q, boolean mine) {
        var page = q.<UserReport>page();
        String status = AdminSupport.enumFilter(Status.class, q.getStatus());
        String type = AdminSupport.enumFilter(TargetType.class, q.getTargetType());
        var query =
                new LambdaQueryWrapper<UserReport>()
                        .eq(status != null, UserReport::getStatus, status)
                        .eq(type != null, UserReport::getTargetType, type)
                        .eq(q.getTargetId() != null, UserReport::getTargetId, q.getTargetId());
        if (mine) query.eq(UserReport::getReporterId, current.requireUserId());
        else if (q.getReporterId() != null) query.eq(UserReport::getReporterId, q.getReporterId());
        if (!q.keyword().isEmpty()) query.like(UserReport::getReason, q.keyword());
        if (q.getStartDate() != null)
            query.ge(UserReport::getCreatedAt, q.getStartDate().atStartOfDay());
        if (q.getEndDate() != null)
            query.lt(UserReport::getCreatedAt, q.getEndDate().plusDays(1).atStartOfDay());
        reports.selectPage(page, query.orderByDesc(UserReport::getCreatedAt, UserReport::getId));
        return PageResponse.success(
                page.getRecords().stream().map(ReportVO::from).toList(),
                page.getCurrent(),
                page.getTotal(),
                page.getSize());
    }

    public ReportVO detail(long id, boolean mine) {
        var report = reports.selectById(id);
        if (report == null || (mine && report.getReporterId() != current.requireUserId()))
            throw AdminSupport.missing("举报");
        return ReportVO.from(report);
    }

    @Transactional
    public ReportVO handle(long id, ReportHandleRequest request) {
        StpUtil.checkRoleOr("ADMIN", "SUPER_ADMIN");
        String status = AdminSupport.enumFilter(Status.class, request.status());
        String reason = AdminSupport.reason(request.reason());
        if (status == null || "PENDING".equals(status))
            throw new BizException("INVALID_ARGUMENT", "处理状态必须为 RESOLVED 或 REJECTED");
        var report = reports.selectForUpdate(id);
        if (report == null) throw AdminSupport.missing("举报");
        if (!"PENDING".equals(report.getStatus())) throw AdminSupport.conflict("举报已被处理");
        report.setStatus(status);
        report.setHandleReason(reason);
        report.setHandledAt(AdminSupport.now());
        report.setUpdatedAt(report.getHandledAt());
        if (reports.updateById(report) != 1) throw AdminSupport.conflict("举报状态已变化");
        audit.record(current.requireUserId(), "REPORT", id, "HANDLE", status, reason);
        events.publishEvent(new NoticeEvents.Report(report.getReporterId(), id, status, reason));
        return ReportVO.from(report);
    }

    private void validateTarget(String type, long id, long reporter) {
        switch (type) {
            case "USER" -> {
                if (users.selectById(id) == null) throw AdminSupport.missing("用户");
                if (id == reporter) throw AdminSupport.conflict("不能举报自己");
            }
            case "ITEM" -> {
                var item = items.selectById(id);
                if (item == null) throw AdminSupport.missing("商品");
                if (item.getSellerId() == reporter) throw AdminSupport.conflict("不能举报自己的商品");
            }
            case "ORDER" -> {
                var order = orders.selectById(id);
                if (order == null) throw AdminSupport.missing("订单");
                if (order.getBuyerId() != reporter && order.getSellerId() != reporter)
                    throw new BizException("AUTH_FORBIDDEN", "只能举报本人参与的订单");
            }
            default -> throw new BizException("INVALID_ARGUMENT", "举报类型无效");
        }
    }
}
