package cn.lwccxy.campusloop.ai.domain.dto;

import lombok.Getter;
import lombok.Setter;

/** 提交用户补充信息并恢复指定会话的请求参数。 */
@Getter
@Setter
public class ChatResumeDTO{

    private Long conversationId;

    private String toolCallId;

    private String answer;
}
