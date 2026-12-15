package cn.lwccxy.campusloop.business.trade.domain.vo;

import lombok.Builder;
import lombok.Value;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Value
@Builder
public class OrderVO {
    Long id;
    String orderNo;
    Long itemId;
    String itemTitle;
    String itemDescription;
    List<String> itemImageUrls;
    BigDecimal itemPrice;
    Long buyerId;
    Long sellerId;
    BigDecimal orderAmount;
    String meetupLocation;
    String orderStatus;
    String paymentStatus;
    String alipayTradeNo;
    LocalDateTime paymentDeadlineAt;
    LocalDateTime paidAt;
    String refundStatus;
    String refundNo;
    String refundReason;
    LocalDateTime refundedAt;
    LocalDateTime completedAt;
    LocalDateTime closedAt;
    String closeReason;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
    ItemSnapshotVO snapshot;
}
