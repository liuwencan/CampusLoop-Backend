package cn.lwccxy.campusloop.common.enums;
/**
 * 定义校园身份和实名认证申请的审核、通过及撤销状态。
 */

public enum VerificationStatus {
    /** PENDING 表示认证资料已提交，等待审核或验证。 */
    PENDING,
    /** VERIFIED 表示认证已通过。 */
    VERIFIED,
    /** REJECTED 表示认证申请未通过。 */
    REJECTED,
    /** REVOKED 表示此前通过的认证已被撤销。 */
    REVOKED
}
