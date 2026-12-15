package cn.lwccxy.campusloop.business.identity.domain.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
/** LoginRequest：请求参数。 */
@Data
public class LoginRequest {
    @NotBlank
    @Pattern(regexp = "PHONE_PASSWORD|PHONE_CODE|USERNAME_PASSWORD")
    private String loginMode;

    @Pattern(regexp = "^1[3-9]\\d{9}$")
    private String phone;

    @Size(min = 3, max = 64)
    private String username;

    @Size(min = 8, max = 72)
    private String password;

    @Pattern(regexp = "\\d{6}")
    private String code;
}
