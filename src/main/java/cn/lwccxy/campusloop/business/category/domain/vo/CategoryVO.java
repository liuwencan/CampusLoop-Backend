package cn.lwccxy.campusloop.business.category.domain.vo;

import lombok.Builder;
import lombok.Value;
/** CategoryVO：接口响应数据。 */
@Value
@Builder
public class CategoryVO {
    Long id;
    String name;
    Integer sortOrder;
    Boolean enabled;
}
