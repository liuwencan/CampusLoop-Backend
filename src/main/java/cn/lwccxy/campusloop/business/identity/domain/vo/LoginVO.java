package cn.lwccxy.campusloop.business.identity.domain.vo;

import lombok.Builder;
import lombok.Value;
/** LoginVO：接口响应数据。 */
@Value
@Builder
public class LoginVO {
    Long userId;
    String token;
    UserProfileVO profile;
}
