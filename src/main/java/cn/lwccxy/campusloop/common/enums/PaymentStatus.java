package cn.lwccxy.campusloop.common.enums;
/**
 * 定义订单支付流水的未支付、成功、失败和关闭状态。
 */

public enum PaymentStatus {
    /** UNPAID 表示尚未创建成功支付记录。 */
    UNPAID,
    /** PAID 表示模拟支付已成功。 */
    PAID,
    /** PAYMENT_FAILED 表示最近一次支付尝试失败。 */
    PAYMENT_FAILED,
    /** CLOSED 表示支付入口已关闭且不能继续支付。 */
    CLOSED
}
