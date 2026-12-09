package cn.lwccxy.campusloop.system.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.campusloop.business.identity.domain.entity.SysUser;
import cn.lwccxy.campusloop.business.identity.mapper.SysUserMapper;
import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import cn.lwccxy.campusloop.common.security.SessionManager;
import cn.lwccxy.campusloop.system.admin.service.AdminAccountService;
import cn.lwccxy.campusloop.system.admin.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
/** AdminAccountServiceImpl：业务服务实现。 */
@Service
public class AdminAccountServiceImpl implements AdminAccountService {
    private final SysUserMapper userMapper;
    private final CurrentUserContext currentUser;
    private final SessionManager sessionManager;
    private final AuditLogService auditLogService;

    public AdminAccountServiceImpl(SysUserMapper userMapper, CurrentUserContext currentUser,
                                   SessionManager sessionManager, AuditLogService auditLogService) {
        this.userMapper = userMapper;
        this.currentUser = currentUser;
        this.sessionManager = sessionManager;
        this.auditLogService = auditLogService;
    }
    /** 仅允许超级管理员调整角色并记录审计。 */

    @Override
    @Transactional
    public void changeRole(long targetUserId, String role) {
        requireSuperAdmin();
        long operatorId = currentUser.requireUserId();
        if (operatorId == targetUserId) throw new BizException("RESOURCE_CONFLICT", "不能修改自己的管理员角色");
        SysUser target = requireUser(targetUserId);
        if ("SUPER_ADMIN".equals(target.getRole())) {
            throw new BizException("AUTH_FORBIDDEN", "不能通过此接口修改超级管理员");
        }
        target.setRole(role.trim());
        if (userMapper.updateById(target) != 1) throw new BizException("RESOURCE_CONFLICT", "用户状态已变化");
        auditLogService.record(operatorId, "USER", targetUserId, "CHANGE_ROLE", "SUCCESS", "角色变更为 " + role.trim());
    }
    /** 封禁普通账号、注销会话并记录原因。 */

    @Override
    @Transactional
    public void ban(long targetUserId, String reason) {
        if (!StpUtil.hasRoleOr("ADMIN", "SUPER_ADMIN")) throw new BizException("AUTH_FORBIDDEN", "无权封禁用户");
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new BizException("INVALID_ARGUMENT", "封禁原因不能为空且不能超过 500 字");
        }
        long operatorId = currentUser.requireUserId();
        if (operatorId == targetUserId) throw new BizException("RESOURCE_CONFLICT", "不能封禁自己的账号");
        SysUser target = requireUser(targetUserId);
        if ("SUPER_ADMIN".equals(target.getRole())) throw new BizException("AUTH_FORBIDDEN", "不能封禁超级管理员");
        target.setAccountStatus("BANNED");
        if (userMapper.updateById(target) != 1) throw new BizException("RESOURCE_CONFLICT", "用户状态已变化");
        sessionManager.logoutUser(targetUserId);
        auditLogService.record(operatorId, "USER", targetUserId, "BAN", "SUCCESS", reason.trim());
    }

    private void requireSuperAdmin() {
        if (!StpUtil.hasRole("SUPER_ADMIN")) throw new BizException("AUTH_FORBIDDEN", "仅超级管理员可执行此操作");
    }

    private SysUser requireUser(long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) throw new BizException("RESOURCE_NOT_FOUND", "用户不存在");
        return user;
    }
}
