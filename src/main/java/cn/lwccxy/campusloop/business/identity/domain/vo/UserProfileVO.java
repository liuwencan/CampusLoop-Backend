package cn.lwccxy.campusloop.business.identity.domain.vo;

import lombok.Builder;
import lombok.Value;
/** UserProfileVO：接口响应数据。 */
@Value
@Builder
public class UserProfileVO {
    Long id;
    String username;
    String nickname;
    String avatarUrl;
    String role;
    String accountStatus;
    String campusIdentityStatus;
    String realIdentityStatus;
}
