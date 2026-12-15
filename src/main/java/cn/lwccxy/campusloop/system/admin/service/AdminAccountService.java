package cn.lwccxy.campusloop.system.admin.service;
/** AdminAccountService：业务服务接口。 */
public interface AdminAccountService {
    /** 修改普通用户或管理员角色。 */
    void changeRole(long targetUserId, String role);

    /** 兼容旧封禁入口，停用账号并注销其会话。 */
    void ban(long targetUserId, String reason);
}
