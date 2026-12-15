package cn.lwccxy.campusloop.common.enums;
/**
 * 平台角色与内置服务身份。
 */

public enum UserRole {
    /** USER 表示普通平台用户，可作为买家或卖家参与业务。 */
    USER,
    /** ADMIN 表示可执行日常审核和运营管理的管理员。 */
    ADMIN,
    /** SUPER_ADMIN 表示拥有管理员账号管理权限的超级管理员。 */
    SUPER_ADMIN,
    /** AI 是服务端内置的助手身份，禁止通过普通登录接口登录。 */
    AI,
    /** 内置通知身份，仅允许服务端投递。 */
    SYSTEM
}
