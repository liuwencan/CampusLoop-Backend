package cn.lwccxy.campusloop.business.identity.domain.vo;

import lombok.Builder;
import lombok.Value;
/** CampusIdentityReviewVO：接口响应数据。 */
@Value
@Builder
public class CampusIdentityReviewVO {
    Long id;
    Long userId;
    String status;
    String studentNumber;
    String realName;
    String schoolName;
    String campusName;
    String reviewReason;
}
