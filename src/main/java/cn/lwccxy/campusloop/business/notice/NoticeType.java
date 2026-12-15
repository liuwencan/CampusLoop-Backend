package cn.lwccxy.campusloop.business.notice;

/** 对外协议，枚举名写入消息历史。 */
public enum NoticeType {
    ITEM_REVIEW_APPROVED("商品审核通过", "SUCCESS"),
    ITEM_REVIEW_REJECTED("商品审核未通过", "ERROR"),
    ITEM_FORCE_OFF_SHELF("商品下架通知", "WARNING"),
    CAMPUS_AUTH_APPROVED("校园认证通过", "SUCCESS"),
    CAMPUS_AUTH_REJECTED("校园认证未通过", "ERROR"),
    REAL_AUTH_APPROVED("实名认证通过", "SUCCESS"),
    REAL_AUTH_REJECTED("实名认证未通过", "ERROR"),
    ORDER_CREATED("收到新订单", "INFO"),
    ORDER_PAID("买家已付款", "SUCCESS"),
    ORDER_CANCELLED("订单已取消", "WARNING"),
    ORDER_COMPLETED("交易完成", "SUCCESS"),
    ORDER_PAYMENT_EXPIRING("订单即将超时", "WARNING"),
    ORDER_REFUND_SUCCESS("退款成功", "SUCCESS"),
    REPORT_RESOLVED("举报处理结果", "INFO"),
    ACCOUNT_UNBANNED("账号已恢复", "SUCCESS"),
    SYSTEM_ANNOUNCEMENT("平台公告", "INFO");

    final String title;
    final String level;

    NoticeType(String title, String level) {
        this.title = title;
        this.level = level;
    }
}
