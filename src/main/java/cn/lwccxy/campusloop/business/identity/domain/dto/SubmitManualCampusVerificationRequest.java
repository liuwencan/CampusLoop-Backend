package cn.lwccxy.campusloop.business.identity.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
/** SubmitManualCampusVerificationRequest：请求参数。 */
@Data
public class SubmitManualCampusVerificationRequest {
    @NotBlank
    @Size(max = 512)
    private String studentNumber;

    @NotBlank
    @Size(max = 100)
    private String realName;

    @NotBlank
    @Size(max = 128)
    private String schoolName;

    @NotBlank
    @Size(max = 128)
    private String campusName;
}
