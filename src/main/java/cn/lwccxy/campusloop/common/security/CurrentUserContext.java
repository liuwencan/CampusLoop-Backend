package cn.lwccxy.campusloop.common.security;

import cn.dev33.satoken.stp.StpUtil;
import org.springframework.stereotype.Component;
/** CurrentUserContext：安全组件。 */
@Component
public class CurrentUserContext {
    public long requireUserId() {
        return StpUtil.getLoginIdAsLong();
    }
}
