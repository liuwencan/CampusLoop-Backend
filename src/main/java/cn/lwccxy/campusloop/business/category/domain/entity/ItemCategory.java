package cn.lwccxy.campusloop.business.category.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
/** ItemCategory：业务数据实体。 */
@Data
@TableName("item_category")
public class ItemCategory {
    /** 数据库记录的唯一主键编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 分类名称或业务对象名称。 */
    private String name;
    /** 记录在列表或图片中的展示顺序。 */
    private Integer sortOrder;
    /** 分类是否启用。 */
    private Integer enabled;
    /** 记录创建时间。 */
    private LocalDateTime createdAt;
    /** 记录最近更新时间。 */
    private LocalDateTime updatedAt;
}
