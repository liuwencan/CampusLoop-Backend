package cn.lwccxy.campusloop.business.identity.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
/** ReviewDecisionRequest：请求参数。 */
@Data
public class ReviewDecisionRequest {
    @NotBlank
    /** 操作或审核原因说明。 */
    @Size(max = 500)
    private String reason;
}
