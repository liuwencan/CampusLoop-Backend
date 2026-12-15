package cn.lwccxy.campusloop.ai.domain.dto;

import lombok.Getter;
import lombok.Setter;

/** 指定需要中断的会话。 */
@Getter
@Setter
public class ChatInterruptDTO{

    private Long conversationId;
}