package cn.lwccxy.campusloop.business.identity.domain.vo;

import lombok.Builder;
import lombok.Value;
/** RealIdentityVO：接口响应数据。 */
@Value
@Builder
public class RealIdentityVO {
    String status;
    String maskedIdNumber;
    String reviewReason;
}
