package cn.lwccxy.campusloop.common.security;

import cn.dev33.satoken.stp.StpUtil;
import org.springframework.stereotype.Component;
/** SaTokenSessionManager：安全组件。 */
@Component
public class SaTokenSessionManager implements SessionManager {
    /** 验证账号凭据并创建登录会话。 */
    @Override
    public String login(long userId) {
        StpUtil.login(userId);
        return StpUtil.getTokenValue();
    }
    /** 该方法执行当前组件声明的业务职责。 */

    @Override
    public void logoutCurrent() {
        StpUtil.logout();
    }
    /** 该方法执行当前组件声明的业务职责。 */

    @Override
    public void logoutUser(long userId) {
        StpUtil.logout(userId);
    }
}
