package com.pmf.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 服务统一配置属性绑定（前缀：{@code ai}）。
 */
@Data
@ConfigurationProperties(prefix = "ai")
public class AiProperties {

    private DeepSeek deepseek = new DeepSeek();
    private Memory memory = new Memory();
    private Rag rag = new Rag();
    private Revenue revenue = new Revenue();

    @Data
    public static class DeepSeek {
        private String baseUrl = "https://api.deepseek.com/v1";
        private String apiKey = "";
        private String modelName = "deepseek-v4-flash";
        private double temperature = 0.2;
        private long timeoutSeconds = 60;
        private boolean logIo = false;
    }

    @Data
    public static class Memory {
        /** 滑动窗口最大消息条数：1 System + N 轮 × 4 条（User / ToolCall / ToolResult / AI） */
        private int maxMessages = 21;
        /** 单机内存模式下会话空闲过期时间（分钟） */
        private long ttlMinutes = 30;
        /** 单机内存模式下最大并发活跃会话数，防止内存无限增长 */
        private int maxSessions = 1000;
    }

    @Data
    public static class Rag {
        private String knowledgePattern = "classpath*:knowledge/*.md";
        private int chunkSize = 180;
        private int chunkOverlap = 30;
        private int maxResults = 3;
        private double minScore = 0.72;
    }

    @Data
    public static class Revenue {
        /** 营收数据源模式：mock（本地脱敏仿真） / feign（生产 OpenFeign 远程调用） */
        private String mode = "mock";
    }
}
