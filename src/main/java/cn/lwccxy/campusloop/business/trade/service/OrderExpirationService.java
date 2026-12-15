package cn.lwccxy.campusloop.business.trade.service;

import cn.lwccxy.campusloop.business.trade.domain.entity.TradeOrder;
import cn.lwccxy.campusloop.business.trade.mapper.TradeOrderMapper;
import cn.lwccxy.campusloop.common.enums.OrderStatus;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
/** OrderExpirationService：业务服务接口。 */
@Service
public class OrderExpirationService {
    private static final int BATCH_SIZE = 100;
    private final TradeOrderMapper orderMapper;
    private final TradeOrderService orders;

    public OrderExpirationService(TradeOrderMapper orderMapper, TradeOrderService orders) {
        this.orderMapper = orderMapper;
        this.orders = orders;
    }

    /** 批量处理已超过支付期限的待支付订单。
     * @return 本次成功关闭的订单数量
     */
    public int expireDueOrders() {
        List<Long> dueIds = orderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                        .select(TradeOrder::getId)
                        .eq(TradeOrder::getOrderStatus, OrderStatus.PENDING_PAYMENT.name())
                        .le(TradeOrder::getPaymentDeadlineAt, LocalDateTime.now(java.time.ZoneId.of("Asia/Shanghai")))
                        .orderByAsc(TradeOrder::getPaymentDeadlineAt)
                        .last("LIMIT " + BATCH_SIZE)).stream()
                .map(TradeOrder::getId).toList();
        int expired = 0;
        for (Long id : dueIds) {
            if (expireOne(id)) expired++;
        }
        return expired;
    }
    /** 锁定并幂等关闭单笔已超时订单。 */

    public boolean expireOne(long orderId) {
        return orders.expireOne(orderId);
    }
}
