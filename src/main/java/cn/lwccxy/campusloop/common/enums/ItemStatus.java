package cn.lwccxy.campusloop.common.enums;
/**
 * 商品统一状态及允许的迁移。订单占用单独通过进行中订单判断。
 */

public enum ItemStatus {
    /** 提交发布或修改后，等待管理员审核。 */
    PENDING_REVIEW,
    /** 审核未通过，允许修改后重新提交。 */
    REJECTED,
    /** ON_SALE 表示商品审核通过且可供购买。 */
    ON_SALE,
    /** SOLD 表示商品已完成售出。 */
    SOLD,
    /** 卖家主动下架，尚未售出，允许修改后重新提交审核。 */
    OFF_SHELF;

    public boolean canTransitionTo(ItemStatus target) {
        return switch (this) {
            case PENDING_REVIEW -> target == ON_SALE || target == REJECTED;
            case ON_SALE -> target == PENDING_REVIEW || target == OFF_SHELF || target == SOLD;
            case REJECTED, OFF_SHELF -> target == PENDING_REVIEW;
            case SOLD -> false;
        };
    }
}
