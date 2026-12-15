package cn.lwccxy.campusloop.business.identity.domain.vo;

import lombok.Builder;
import lombok.Value;
/** RealIdentityReviewVO：接口响应数据。 */
@Value
@Builder
public class RealIdentityReviewVO {
    Long id;
    Long userId;
    String status;
    String maskedIdNumber;
    String reviewReason;
}
