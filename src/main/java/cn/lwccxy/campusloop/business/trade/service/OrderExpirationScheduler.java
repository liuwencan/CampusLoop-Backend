package cn.lwccxy.campusloop.business.trade.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
/** OrderExpirationScheduler：业务服务接口。 */
@Component
public class OrderExpirationScheduler {
    private final OrderExpirationService expirationService;

    public OrderExpirationScheduler(OrderExpirationService expirationService) {
        this.expirationService = expirationService;
    }
    /** 批量扫描并处理已超过支付期限的订单。 */

    @Scheduled(fixedDelayString = "${campusloop.trade.expiration-interval-ms:60000}")
    public void expireDueOrders() {
        expirationService.expireDueOrders();
    }
}
