package cn.lwccxy.campusloop.business.item.domain.vo;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.util.List;
/** ItemReviewVO：接口响应数据。 */
@Value
@Builder
public class ItemReviewVO {
    Long id;
    Long sellerId;
    Long categoryId;
    String title;
    String description;
    BigDecimal price;
    String conditionLevel;
    String status;
    List<String> imageUrls;
}
