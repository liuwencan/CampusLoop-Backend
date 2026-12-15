package cn.lwccxy.campusloop.business.favorite.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
/** UserBrowseHistory：业务数据实体。 */
@Data
@TableName("user_browse_history")
public class UserBrowseHistory {
    /** 数据库记录的唯一主键编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 关联用户编号。 */
    private Long userId;
    /** 关联商品编号。 */
    private Long itemId;
    /** 该用户浏览此商品的累计次数。 */
    private Integer viewCount;
    /** 该用户最近浏览此商品的时间。 */
    private LocalDateTime lastViewedAt;
}
