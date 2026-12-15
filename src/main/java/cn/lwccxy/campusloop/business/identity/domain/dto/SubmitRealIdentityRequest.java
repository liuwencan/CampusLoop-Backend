package cn.lwccxy.campusloop.business.identity.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
/** SubmitRealIdentityRequest：请求参数。 */
@Data
public class SubmitRealIdentityRequest {
    @NotBlank
    /** realName 字段，用于保存当前对象的对应业务数据。 */
    @Size(max = 100)
    private String realName;

    @NotBlank
    /** idNumber 字段，用于保存当前对象的对应业务数据。 */
    @Pattern(regexp = "(?i)([0-9]{17}[0-9X])")
    private String idNumber;
}
