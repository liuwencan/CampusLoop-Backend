package cn.lwccxy.campusloop.ai.config;

import io.agentscope.core.formatter.openai.OpenAIChatFormatter;
import io.agentscope.core.model.DashScopeChatModel;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.OpenAIChatModel;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ModelConfig {
    @Bean("campusAgentModel")
    @ConditionalOnMissingBean(name = "campusAgentModel")
    public Model campusAgentModel() {
        // 强推理模型复用从应用配置注入的百炼密钥。
        Model model =
                OpenAIChatModel.builder()
                        .modelName("Ling-3.1-flash")
                        .stream(true) // 是否流式输出
                        .baseUrl("https://api.ant-ling.com")
                        .apiKey("sk-studio-ba05182380004560ae879303003e599e")
                        .formatter(new OpenAIChatFormatter())
                        .build();
        return model;
    }
}
