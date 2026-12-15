package cn.lwccxy.campusloop.business.identity.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
/** ChangePasswordRequest：请求参数。 */
@Data
public class ChangePasswordRequest {
    /** 当前账号绑定的手机号。 */
    @NotBlank
    @Pattern(regexp = "^1[3-9]\\d{9}$")
    private String phone;

    /** Redis 中保存的六位短信验证码。 */
    @NotBlank
    @Pattern(regexp = "\\d{6}")
    private String code;

    @NotBlank
    /** newPassword 字段，用于保存当前对象的对应业务数据。 */
    @Size(min = 8, max = 72)
    private String newPassword;
}
