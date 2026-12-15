package cn.lwccxy.campusloop.business.chat.domain.vo;

/** 公开昵称、头像和角色，不返回账号敏感信息。 */
public record ChatUserVO(Long id, String nickname, String avatarUrl, String role) {}
