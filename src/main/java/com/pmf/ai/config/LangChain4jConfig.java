package com.pmf.ai.config;

import com.pmf.ai.assistant.OperationAssistant;
import com.pmf.ai.memory.ExpiringChatMemoryStore;
import com.pmf.ai.tool.GasKnowledgeBaseTools;
import com.pmf.ai.tool.GasOperationTools;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * LangChain4j 模型客户端、会话记忆存储及 AI Service 装配配置。
 */
@Slf4j
@Configuration
@EnableConfigurationProperties(AiProperties.class)
public class LangChain4jConfig {

    @Bean
    public ChatModel chatModel(AiProperties properties) {
        AiProperties.DeepSeek cfg = properties.getDeepseek();
        if (!StringUtils.hasText(cfg.getApiKey())) {
            log.warn("DEEPSEEK_API_KEY is not configured; LLM calls will fail until provided.");
        }
        return OpenAiChatModel.builder()
                .baseUrl(cfg.getBaseUrl())
                .apiKey(cfg.getApiKey())
                .modelName(cfg.getModelName())
                .temperature(cfg.getTemperature())
                .timeout(Duration.ofSeconds(cfg.getTimeoutSeconds()))
                .logRequests(cfg.isLogIo())
                .logResponses(cfg.isLogIo())
                .build();
    }

    @Bean
    public StreamingChatModel streamingChatModel(AiProperties properties) {
        AiProperties.DeepSeek cfg = properties.getDeepseek();
        return OpenAiStreamingChatModel.builder()
                .baseUrl(cfg.getBaseUrl())
                .apiKey(cfg.getApiKey())
                .modelName(cfg.getModelName())
                .temperature(cfg.getTemperature())
                .timeout(Duration.ofSeconds(cfg.getTimeoutSeconds()))
                .logRequests(cfg.isLogIo())
                .logResponses(cfg.isLogIo())
                .build();
    }

    /**
     * 会话记忆存储抽象。
     * 单机部署采用带空闲 TTL 与容量上限的内存实现；多实例集群部署时替换为 Redis 实现即可。
     */
    @Bean
    public ChatMemoryStore chatMemoryStore(AiProperties properties) {
        AiProperties.Memory mem = properties.getMemory();
        return new ExpiringChatMemoryStore(Duration.ofMinutes(mem.getTtlMinutes()), mem.getMaxSessions());
    }

    @Bean
    public OperationAssistant operationAssistant(ChatModel chatModel,
                                                 StreamingChatModel streamingChatModel,
                                                 GasOperationTools gasOperationTools,
                                                 GasKnowledgeBaseTools gasKnowledgeBaseTools,
                                                 ChatMemoryStore chatMemoryStore,
                                                 AiProperties properties) {
        int maxMessages = properties.getMemory().getMaxMessages();
        return AiServices.builder(OperationAssistant.class)
                .chatModel(chatModel)
                .streamingChatModel(streamingChatModel)
                .tools(gasOperationTools, gasKnowledgeBaseTools)
                .chatMemoryProvider(memoryId -> MessageWindowChatMemory.builder()
                        .id(memoryId)
                        .maxMessages(maxMessages)
                        .chatMemoryStore(chatMemoryStore)
                        .build())
                .build();
    }
}
