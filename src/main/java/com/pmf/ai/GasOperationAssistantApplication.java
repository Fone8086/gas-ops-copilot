package com.pmf.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Gas Ops Copilot 服务启动类。
 *
 * <p>作为独立的 AI 能力微服务部署（JDK 17 + Spring Boot 3），通过 OpenFeign 远程调用
 * 与燃气核心营收系统解耦集成，支持实时业务工具调用（Function Calling）、Agentic RAG
 * 知识库检索及多轮会话记忆管理。</p>
 */
@SpringBootApplication
public class GasOperationAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(GasOperationAssistantApplication.class, args);
    }
}
