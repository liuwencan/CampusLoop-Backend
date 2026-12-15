package cn.lwccxy.campusloop.business.trade.domain.vo;

import lombok.Builder;
import lombok.Value;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Value
@Builder
public class ItemSnapshotVO {
    Long id;
    String title;
    String description;
    BigDecimal price;
    String categoryName;
    String conditionLevel;
    List<String> imageUrls;
    LocalDateTime createdAt;
}
