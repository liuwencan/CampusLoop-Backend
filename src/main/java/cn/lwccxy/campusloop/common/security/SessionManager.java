package cn.lwccxy.campusloop.common.security;
/** SessionManager：安全组件。 */
public interface SessionManager {
    String login(long userId);

    void logoutCurrent();

    void logoutUser(long userId);
}
