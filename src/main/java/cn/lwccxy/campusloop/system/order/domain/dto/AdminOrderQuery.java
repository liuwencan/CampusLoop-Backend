package cn.lwccxy.campusloop.system.order.domain.dto;

import cn.lwccxy.campusloop.system.common.AdminQuery;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AdminOrderQuery extends AdminQuery {
    private Long buyerId;
    private Long sellerId;
    private Long itemId;
    private String orderStatus;
    private String paymentStatus;
    private String refundStatus;
}
