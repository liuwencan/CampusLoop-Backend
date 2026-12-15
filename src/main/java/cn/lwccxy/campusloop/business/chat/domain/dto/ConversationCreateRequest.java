package cn.lwccxy.campusloop.business.chat.domain.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** 从商品详情进入咨询，卖家由服务端查询。 */
public record ConversationCreateRequest(@NotNull @Positive Long itemId) {}
