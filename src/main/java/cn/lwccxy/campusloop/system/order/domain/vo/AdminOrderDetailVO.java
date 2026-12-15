package cn.lwccxy.campusloop.system.order.domain.vo;

import cn.lwccxy.campusloop.business.trade.domain.vo.OrderVO;

public record AdminOrderDetailVO(OrderVO order, String buyerNickname, String sellerNickname) {}
