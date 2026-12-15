package cn.lwccxy.campusloop.ai.tool;

import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import io.agentscope.core.message.ToolResultBlock;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.*;

/** 澄清作为普通对话轮次，用户下次发消息即可继续，不持有等待用户的服务端任务。 */
public class AskUserTool {
    private final ObjectMapper json = new ObjectMapper();
    @Tool(name = "ask_user", description = "提出一个影响任务继续执行的关键澄清问题，可提供选项。调用后转述问题并结束本轮，等待用户下一条普通消息。")
    public ToolResultBlock askUser(
            @ToolParam(name = "question", description = "向用户提出的关键问题") String question,
            @ToolParam(name = "options", description = "可选回答，最多六项", required = false) List<String> options) {
        if (question == null || question.isBlank() || question.length() > 500
                || (options != null && (options.size() > 6 || options.stream().anyMatch(s -> s == null || s.length() > 100)))) {
            return encode(Map.of("type", "tool_error", "code", "INVALID_ARGUMENT", "message", "澄清问题或选项不合法"));
        }
        return encode(Map.of("type", "ask", "question", question,
                "options", options == null ? List.of() : options,
                "instruction", "请转述问题并结束本轮，等待用户下一条普通消息"));
    }

    private ToolResultBlock encode(Map<String, Object> data) {
        try { return ToolResultBlock.text(json.writeValueAsString(data)); }
        catch (JsonProcessingException ex) { throw new IllegalStateException("澄清信息无法编码", ex); }
    }
}
