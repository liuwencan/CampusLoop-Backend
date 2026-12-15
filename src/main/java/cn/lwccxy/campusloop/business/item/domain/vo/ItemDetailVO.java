package cn.lwccxy.campusloop.business.item.domain.vo;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
/** ItemDetailVO：接口响应数据。 */
@Value
@Builder
public class ItemDetailVO {
    Long id;
    Long sellerId;
    /** 卖家的公开昵称。 */
    String sellerNickname;
    /** 卖家头像的完整 URL，未设置时为 null。 */
    String sellerAvatarUrl;
    Long categoryId;
    String title;
    String description;
    BigDecimal price;
    String conditionLevel;
    String tradeMethod;
    String meetupLocation;
    String status;
    /** 最近一轮审核的驳回原因，仅驳回状态有值。 */
    String rejectionReason;
    LocalDateTime createdAt;
    Long viewCount;
    Long favoriteCount;
    List<String> imageUrls;
}
