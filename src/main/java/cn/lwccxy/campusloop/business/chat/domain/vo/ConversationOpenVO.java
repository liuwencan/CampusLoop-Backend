package cn.lwccxy.campusloop.business.chat.domain.vo;

/** 打开聊天只返回商品上下文，发送ITEM消息后才写入聊天记录。 */
public record ConversationOpenVO(ChatConversationVO conversation, ChatItemVO item) {}
