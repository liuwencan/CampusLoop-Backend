package cn.lwccxy.campusloop.common.enums;
/**
 * 定义用户账号的正常和停用状态。
 */

public enum AccountStatus {
    /** ACTIVE 表示账号可正常登录和使用平台功能。 */
    ACTIVE,
    /** DISABLED 表示账号已停用，无法登录，可由管理员恢复。 */
    DISABLED
}
