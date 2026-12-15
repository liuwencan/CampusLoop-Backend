package cn.lwccxy.campusloop.business.pay.service;

import cn.lwccxy.campusloop.business.trade.domain.entity.TradeOrder;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/** 外部支付边界，订单服务不依赖SDK的具体响应类。 */
public interface AlipayGateway {
    enum PaymentState { WAITING, PAID, CLOSED, NOT_FOUND, UNKNOWN }
    record PaymentResult(PaymentState state, String orderNo, String tradeNo, BigDecimal amount, LocalDateTime paidAt) { }
    enum RefundState { SUCCESS, FAILED, NOT_FOUND, UNKNOWN }
    record RefundResult(RefundState state, LocalDateTime refundedAt) { }
    String pagePay(TradeOrder order);
    PaymentResult query(String orderNo);
    boolean close(String orderNo);
    RefundResult refund(TradeOrder order);
    RefundResult queryRefund(TradeOrder order);
    boolean verifyNotification(Map<String, String> parameters);
}
