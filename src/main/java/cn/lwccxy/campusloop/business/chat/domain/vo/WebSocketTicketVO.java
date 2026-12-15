package cn.lwccxy.campusloop.business.chat.domain.vo;

/** 临时单次票据，不能代替登录令牌。 */
public record WebSocketTicketVO(String ticket, int expiresInSeconds, String path) {}
