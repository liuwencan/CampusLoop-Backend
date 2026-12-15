package cn.lwccxy.campusloop.business.favorite.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
/** UserFavorite：业务数据实体。 */
@Data
@TableName("user_favorite")
public class UserFavorite {
    /** 数据库记录的唯一主键编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 关联用户编号。 */
    private Long userId;
    /** 关联商品编号。 */
    private Long itemId;
    /** 记录创建时间。 */
    private LocalDateTime createdAt;
}
