package cn.lwccxy.campusloop.business.chat.websocket;

/** 在业务事务内发布，只在事务提交后推送。 */
public record ChatPushEvent(long firstUserId, long secondUserId, ChatFrame frame) {}
