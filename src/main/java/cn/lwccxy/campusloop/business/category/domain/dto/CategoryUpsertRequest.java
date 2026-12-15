package cn.lwccxy.campusloop.business.category.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
/** CategoryUpsertRequest：请求参数。 */
@Data
public class CategoryUpsertRequest {
    @NotBlank
    /** 分类名称或业务对象名称。 */
    @Size(max = 64)
    private String name;

    /** 记录在列表或图片中的展示顺序。 */
    @NotNull
    private Integer sortOrder;

    /** 分类是否启用。 */
    @NotNull
    private Boolean enabled;
}
