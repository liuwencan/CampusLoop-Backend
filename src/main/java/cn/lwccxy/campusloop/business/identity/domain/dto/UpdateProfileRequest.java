package cn.lwccxy.campusloop.business.identity.domain.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;
/** UpdateProfileRequest：请求参数。 */
@Data
public class UpdateProfileRequest {
    @Size(min = 3, max = 64)
    private String username;

    /** 用户公开昵称。 */
    @Size(min = 1, max = 64)
    private String nickname;

    /** 头像图片的完整 URL。 */
    @Size(max = 512)
    private String avatarUrl;
}
