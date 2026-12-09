package cn.lwccxy.campusloop.system.admin.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
/** AdminRoleUpdateRequest：请求参数。 */
@Data
public class AdminRoleUpdateRequest {
    @NotBlank
    /** 由服务端管理的固定用户角色。 */
    @Pattern(regexp = "ADMIN|USER", message = "角色只能设置为 ADMIN 或 USER")
    private String role;
}
