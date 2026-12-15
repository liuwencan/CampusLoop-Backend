package cn.lwccxy.campusloop.business.trade.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 与订单设计v1.sql对齐；支付及退款信息直接保存在订单。 */
@Data
@TableName(value = "trade_order", autoResultMap = true)
public class TradeOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long itemId;
    private String itemTitle;
    private String itemDescription;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> itemImageUrls;
    private BigDecimal itemPrice;
    private Long buyerId;
    private Long sellerId;
    private BigDecimal orderAmount;
    private String meetupLocation;
    private String orderStatus;
    private String paymentStatus;
    private String alipayTradeNo;
    private LocalDateTime paymentDeadlineAt;
    private LocalDateTime paidAt;
    private String refundStatus;
    private String refundNo;
    private String refundReason;
    private LocalDateTime refundedAt;
    private LocalDateTime completedAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime closedAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String closeReason;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
