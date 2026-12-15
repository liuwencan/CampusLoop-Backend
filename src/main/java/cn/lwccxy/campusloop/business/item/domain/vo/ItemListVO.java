package cn.lwccxy.campusloop.business.item.domain.vo;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
/** ItemListVO：接口响应数据。 */
@Value
@Builder
public class ItemListVO {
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
    String meetupLocation;
    String status;
    String mainImageUrl;
    Long viewCount;
    Long favoriteCount;
}
