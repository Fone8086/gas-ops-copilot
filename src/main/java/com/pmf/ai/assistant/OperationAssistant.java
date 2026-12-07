package com.pmf.ai.assistant;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import reactor.core.publisher.Flux;

/**
 * 燃气营业厅 AI 运营助手核心服务接口。
 *
 * <p>通过 LangChain4j 声明式 AI Service 绑定系统提示词、业务工具集与多轮会话记忆，
 * 同时提供同步调用（供核心系统 OpenFeign 集成）与流式响应（供坐席工作台 SSE 渲染）。</p>
 */
public interface OperationAssistant {

    @SystemMessage(fromResource = "system-prompt.txt")
    String chat(@MemoryId String sessionId, @UserMessage String userMessage);

    @SystemMessage(fromResource = "system-prompt.txt")
    Flux<String> chatInStream(@MemoryId String sessionId, @UserMessage String userMessage);
}
