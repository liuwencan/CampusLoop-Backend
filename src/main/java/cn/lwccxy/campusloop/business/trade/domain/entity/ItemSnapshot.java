package cn.lwccxy.campusloop.business.trade.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@TableName(value = "item_snapshot", autoResultMap = true)
public class ItemSnapshot {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private String title;
    private String description;
    private BigDecimal price;
    private String categoryName;
    private String conditionLevel;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> imageUrls;
    private LocalDateTime createdAt;
}
