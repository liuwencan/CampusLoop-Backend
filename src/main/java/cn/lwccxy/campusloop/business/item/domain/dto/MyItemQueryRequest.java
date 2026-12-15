package cn.lwccxy.campusloop.business.item.domain.dto;

import cn.lwccxy.campusloop.common.enums.ItemStatus;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 本人商品筛选，卖家身份始终从当前登录会话获取。 */
@Data
public class MyItemQueryRequest {
    /** 不传时查询全部状态；已下架 OFF_SHELF 与已售出 SOLD 分开筛选。 */
    private ItemStatus status;

    /** 按商品标题或面交地点模糊匹配，忽略首尾空白。 */
    @Size(max = 255)
    private String keyword;
}
