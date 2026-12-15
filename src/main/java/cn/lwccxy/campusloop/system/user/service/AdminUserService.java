package cn.lwccxy.campusloop.system.user.service;

import org.springframework.context.ApplicationEventPublisher;
import cn.lwccxy.campusloop.business.notice.NoticeEvents;
import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.campusloop.business.identity.domain.entity.*;
import cn.lwccxy.campusloop.business.identity.mapper.*;
import cn.lwccxy.campusloop.business.item.domain.entity.TradeItem;
import cn.lwccxy.campusloop.business.item.mapper.TradeItemMapper;
import cn.lwccxy.campusloop.business.trade.domain.entity.TradeOrder;
import cn.lwccxy.campusloop.business.trade.mapper.TradeOrderMapper;
import cn.lwccxy.campusloop.common.enums.*;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.response.PageResponse;
import cn.lwccxy.campusloop.common.security.*;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import cn.lwccxy.campusloop.system.common.AdminSupport;
import cn.lwccxy.campusloop.system.user.domain.dto.*;
import cn.lwccxy.campusloop.system.user.domain.vo.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class AdminUserService {
    private final ApplicationEventPublisher events;
    private final SysUserMapper users;
    private final CampusIdentityVerificationMapper campuses;
    private final UserIdentityVerificationMapper identities;
    private final TradeItemMapper items;
    private final TradeOrderMapper orders;
    private final CurrentUserContext current;
    private final SessionManager sessions;
    private final AuditLogService audit;

    public PageResponse<AdminUserVO> page(UserQuery q) {
        var page = q.<SysUser>page();
        String role = AdminSupport.enumFilter(UserRole.class, q.getRole());
        String status = AdminSupport.enumFilter(AccountStatus.class, q.getAccountStatus());
        var query =
                new LambdaQueryWrapper<SysUser>()
                        .eq(role != null, SysUser::getRole, role)
                        .eq(status != null, SysUser::getAccountStatus, status);
        if (!q.keyword().isEmpty())
            query.and(
                    w ->
                            w.like(SysUser::getUsername, q.keyword())
                                    .or()
                                    .like(SysUser::getNickname, q.keyword())
                                    .or()
                                    .like(SysUser::getPhone, q.keyword()));
        if (q.getStartDate() != null)
            query.ge(SysUser::getCreatedAt, q.getStartDate().atStartOfDay());
        if (q.getEndDate() != null)
            query.lt(SysUser::getCreatedAt, q.getEndDate().plusDays(1).atStartOfDay());
        users.selectPage(page, query.orderByDesc(SysUser::getCreatedAt, SysUser::getId));
        return PageResponse.success(
                page.getRecords().stream().map(AdminUserVO::from).toList(),
                page.getCurrent(),
                page.getTotal(),
                page.getSize());
    }

    public AdminUserDetailVO detail(long id) {
        SysUser user = require(id);
        var campus =
                campuses.selectOne(
                        new LambdaQueryWrapper<CampusIdentityVerification>()
                                .eq(CampusIdentityVerification::getUserId, id));
        var identity =
                identities.selectOne(
                        new LambdaQueryWrapper<UserIdentityVerification>()
                                .eq(UserIdentityVerification::getUserId, id));
        return new AdminUserDetailVO(
                AdminUserVO.from(user),
                campus == null ? "UNSUBMITTED" : campus.getStatus(),
                identity == null ? "UNSUBMITTED" : identity.getStatus(),
                campus == null ? null : campus.getSchoolName(),
                campus == null ? null : campus.getCampusName(),
                items.selectCount(
                        new LambdaQueryWrapper<TradeItem>().eq(TradeItem::getSellerId, id)),
                orders.selectCount(
                        new LambdaQueryWrapper<TradeOrder>().eq(TradeOrder::getBuyerId, id)),
                orders.selectCount(
                        new LambdaQueryWrapper<TradeOrder>().eq(TradeOrder::getSellerId, id)));
    }

    @Transactional
    public void changeStatus(long id, String status, String reason) {
        StpUtil.checkRoleOr("ADMIN", "SUPER_ADMIN");
        String normalized = AdminSupport.enumFilter(AccountStatus.class, status);
        if (normalized == null) throw new BizException("INVALID_ARGUMENT", "账号状态不能为空");
        String explanation = AdminSupport.reason(reason);
        long operator = current.requireUserId();
        if (id == operator) throw AdminSupport.conflict("不能修改自己的账号状态");
        SysUser user = require(id);
        if ("SUPER_ADMIN".equals(user.getRole())
                || "AI".equals(user.getRole()) || "SYSTEM".equals(user.getRole())
                || ("ADMIN".equals(user.getRole()) && !StpUtil.hasRole("SUPER_ADMIN")))
            throw new BizException("AUTH_FORBIDDEN", "无权修改该管理员的账号状态");
        int changed =
                users.update(
                        null,
                        new LambdaUpdateWrapper<SysUser>()
                                .eq(SysUser::getId, id)
                                .eq(SysUser::getVersion, user.getVersion())
                                .set(SysUser::getAccountStatus, normalized)
                                .set(SysUser::getUpdatedAt, AdminSupport.now())
                                .setSql("version = version + 1"));
        if (changed != 1) throw AdminSupport.conflict("账号状态已变化，请刷新后重试");
        audit.record(operator, "USER", id, "CHANGE_STATUS", normalized, explanation);
        if ("DISABLED".equals(user.getAccountStatus()) && "ACTIVE".equals(normalized)) {
            events.publishEvent(new NoticeEvents.Restored(id, user.getVersion()));
        }
        if (!"ACTIVE".equals(normalized)) {
            // 举报联动等外层事务失败时不注销用户；提交后才撤销会话。
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(
                        new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                sessions.logoutUser(id);
                            }
                        });
            } else sessions.logoutUser(id);
        }
    }

    private SysUser require(long id) {
        SysUser user = users.selectById(id);
        if (user == null) throw AdminSupport.missing("用户");
        return user;
    }
}
