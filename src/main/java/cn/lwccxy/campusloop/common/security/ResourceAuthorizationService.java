package cn.lwccxy.campusloop.common.security;

import cn.lwccxy.campusloop.common.exception.BizException;
import cn.lwccxy.campusloop.common.exception.CommonErrorCode;
import org.springframework.stereotype.Component;

/** 资源不属于当前用户时统一隐藏资源是否存在。 */
@Component
public class ResourceAuthorizationService {
    private final CurrentUserContext currentUser;

    public ResourceAuthorizationService(CurrentUserContext currentUser) {
        this.currentUser = currentUser;
    }

    /** 校验当前登录用户是否为资源所有者。
     * @param ownerId 资源所有者用户编号
     * @return 当前登录用户编号
     * @throws BizException 所有者不匹配时以资源不存在响应隐藏资源
     */
    public long requireOwner(long ownerId) {
        long userId = currentUser.requireUserId();
        if (ownerId != userId) {
            throw new BizException(CommonErrorCode.RESOURCE_NOT_FOUND);
        }
        return userId;
    }

    /** 校验当前登录用户是否为订单买家或卖家。
     * @param buyerId 买家用户编号
     * @param sellerId 卖家用户编号
     * @return 当前登录用户编号
     * @throws BizException 非订单参与者访问时抛出
     */
    public long requireParticipant(long buyerId, long sellerId) {
        long userId = currentUser.requireUserId();
        if (userId != buyerId && userId != sellerId) {
            throw new BizException(CommonErrorCode.RESOURCE_NOT_FOUND);
        }
        return userId;
    }
}
