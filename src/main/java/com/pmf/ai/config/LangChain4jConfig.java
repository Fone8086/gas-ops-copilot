package com.pmf.ai.config;

import com.pmf.ai.assistant.OperationAssistant;
import com.pmf.ai.tool.GasKnowledgeBaseTools;
import com.pmf.ai.tool.GasOperationTools;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import dev.langchain4j.store.memory.chat.InMemoryChatMemoryStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * LangChain4j 模型客户端、会话记忆存储及 AI Service 装配配置。
 */
@Configuration
public class LangChain4jConfig {

    @Value("${ai.deepseek.base-url}")
    private String baseUrl;

    @Value("${ai.deepseek.api-key}")
    private String apiKey;

    @Value("${ai.deepseek.model-name}")
    private String modelName;

    @Value("${ai.deepseek.temperature:0.2}")
    private Double temperature;

    @Value("${ai.deepseek.timeout-seconds:60}")
    private Long timeoutSeconds;

    @Value("${ai.deepseek.log-io:false}")
    private Boolean logIo;

    @Value("${ai.memory.max-messages:21}")
    private Integer maxMessages;

    @Bean
    public ChatModel chatModel() {
        return OpenAiChatModel.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .modelName(modelName)
                .temperature(temperature)
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .logRequests(logIo)
                .logResponses(logIo)
                .build();
    }

    @Bean
    public StreamingChatModel streamingChatModel() {
        return OpenAiStreamingChatModel.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .modelName(modelName)
                .temperature(temperature)
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .logRequests(logIo)
                .logResponses(logIo)
                .build();
    }

    /**
     * 会话记忆存储抽象。
     * 演示环境采用内存存储；生产多实例部署时替换为 Redis 实现（带 TTL 过期策略）即可。
     */
    @Bean
    public ChatMemoryStore chatMemoryStore() {
        return new InMemoryChatMemoryStore();
    }

    @Bean
    public OperationAssistant operationAssistant(ChatModel chatModel,
                                                 StreamingChatModel streamingChatModel,
                                                 GasOperationTools gasOperationTools,
                                                 GasKnowledgeBaseTools gasKnowledgeBaseTools,
                                                 ChatMemoryStore chatMemoryStore) {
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
