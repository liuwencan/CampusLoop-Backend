package cn.lwccxy.campusloop.business.item.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
/** TradeItem：业务数据实体。 */
@Data
@TableName("trade_item")
public class TradeItem {
    /** 数据库记录的唯一主键编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 卖家用户编号。 */
    private Long sellerId;
    /** 商品所属分类编号。 */
    private Long categoryId;
    /** 商品标题。 */
    private String title;
    /** 商品详细描述。 */
    private String description;
    /** 商品标价或订单约定金额。 */
    private BigDecimal price;
    /** 商品成色等级。 */
    private String conditionLevel;
    /** 买卖双方约定的交易方式。 */
    private String tradeMethod;
    /** 线下面交地点。 */
    private String meetupLocation;
    /** 商品统一状态：PENDING_REVIEW/ON_SALE/REJECTED/OFF_SHELF/SOLD。 */
    private String status;
    /** 并发更新使用的乐观锁版本号。 */
    @Version
    private Integer version;
    /** 记录创建时间。 */
    private LocalDateTime createdAt;
    /** 记录最近更新时间。 */
    private LocalDateTime updatedAt;
}
