package cn.lwccxy.campusloop.business.item.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
/** ItemCreateRequest：请求参数。 */
@Data
public class ItemCreateRequest {
    /** 商品所属分类编号。 */
    @NotNull
    private Long categoryId;
    @NotBlank
    /** 商品标题。 */
    @Size(max = 120)
    private String title;
    @NotBlank
    /** 商品详细描述。 */
    @Size(max = 5000)
    private String description;
    @NotNull
    /** 商品标价或订单约定金额。 */
    @DecimalMin(value = "0.01")
    private BigDecimal price;
    @NotBlank
    /** 商品成色等级。 */
    @Size(max = 30)
    private String conditionLevel;
    /** 线下面交地点。 */
    @Size(max = 255)
    private String meetupLocation;
    @Size(max = 12)
    private List<@Size(max = 512) String> imageUrls;
}
