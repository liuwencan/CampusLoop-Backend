package cn.lwccxy.campusloop.business.trade.service;

import cn.lwccxy.campusloop.business.trade.domain.dto.*;
import cn.lwccxy.campusloop.business.trade.domain.entity.TradeOrder;
import cn.lwccxy.campusloop.business.trade.domain.vo.OrderVO;
import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import java.util.Map;

public interface TradeOrderService extends IService<TradeOrder> {
    OrderVO create(long itemId, OrderCreateRequest request);
    List<OrderVO> currentOrders();
    OrderVO detail(long id);
    TradeOrder requirePayable(long id);
    OrderVO refresh(long id);
    OrderVO complete(long id);
    OrderVO cancel(long id);
    OrderVO refund(long id, RefundCreateRequest request);
    void handlePaymentNotification(Map<String, String> parameters);
    boolean expireOne(long id);
}
