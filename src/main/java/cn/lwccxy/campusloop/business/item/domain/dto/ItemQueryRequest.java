package cn.lwccxy.campusloop.business.item.domain.dto;

import cn.lwccxy.campusloop.common.enums.ItemStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.math.BigDecimal;
/** ItemQueryRequest：请求参数。 */
@Data
public class ItemQueryRequest {
    /** 指定卖家用户编号，用于查询该用户主页的公开商品。 */
    @Min(1)
    private Long sellerId;
    /** 公开商品状态，仅支持 ON_SALE、SOLD；查询 SOLD 时必须指定卖家。 */
    private String status = ItemStatus.ON_SALE.name();
    /** keyword 字段，用于保存当前对象的对应业务数据。 */
    private String keyword;
    /** 面交地点关键词，和商品关键词组合筛选；不是学校身份筛选。 */
    @jakarta.validation.constraints.Size(max = 255)
    private String meetupLocation;
    /** 商品所属分类编号。 */
    private Long categoryId;
    /** minPrice 字段，用于保存当前对象的对应业务数据。 */
    private BigDecimal minPrice;
    /** maxPrice 字段，用于保存当前对象的对应业务数据。 */
    private BigDecimal maxPrice;
    /** 商品成色等级。 */
    private String conditionLevel;
    /** sortBy 字段，用于保存当前对象的对应业务数据。 */
    private String sortBy = "newest";
    /** 当前分页页码，从 1 开始。 */
    @Min(1)
    private long pageNo = 1;
    @Min(1)
    /** 每页返回的数据条数。 */
    @Max(100)
    private long pageSize = 10;
}
