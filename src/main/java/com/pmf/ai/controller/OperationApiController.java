package com.pmf.ai.controller;

import com.pmf.ai.assistant.OperationAssistant;
import com.pmf.ai.dto.ChatRequest;
import com.pmf.ai.dto.ChatResponse;
import com.pmf.ai.dto.MemorySnapshotResponse;
import com.pmf.ai.dto.MemorySnapshotResponse.MemoryEntry;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Gas Ops Copilot 对外 HTTP / SSE 接口控制器。
 *
 * <ul>
 *   <li>{@code POST /api/assistant}：同步对话契约，供燃气核心营收系统通过 OpenFeign 远程调用集成。</li>
 *   <li>{@code GET /api/assistant/stream}：SSE 流式对话端点，供坐席 Web 工作台实时渲染。</li>
 *   <li>{@code GET/DELETE /api/assistant/sessions/{sessionId}/memory}：会话上下文窗口查询与重置。</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/api/assistant")
public class OperationApiController {

    private static final String DEFAULT_SESSION_ID = "anonymous";

    private final OperationAssistant assistant;
    private final ChatMemoryStore chatMemoryStore;
    private final int maxMessages;

    public OperationApiController(OperationAssistant assistant,
                                  ChatMemoryStore chatMemoryStore,
                                  @Value("${ai.memory.max-messages:21}") int maxMessages) {
        this.assistant = assistant;
        this.chatMemoryStore = chatMemoryStore;
        this.maxMessages = maxMessages;
    }

    @PostMapping
    public ChatResponse chat(@RequestBody ChatRequest request) {
        if (request == null || !StringUtils.hasText(request.getMessage())) {
            return ChatResponse.fail("message 不能为空");
        }
        String sessionId = resolveSessionId(request.getSessionId());
        try {
            log.info("[API] Chat request: userId={}, sessionId={}", request.getUserId(), sessionId);
            String reply = assistant.chat(sessionId, request.getMessage());
            return ChatResponse.ok(reply);
        } catch (Exception e) {
            log.error("[API] Chat execution failed: sessionId={}, error={}", sessionId, e.getMessage(), e);
            return ChatResponse.fail("AI 服务暂时不可用，请稍后重试。");
        }
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE + ";charset=UTF-8")
    public Flux<ServerSentEvent<String>> chatStream(@RequestParam(required = false) String sessionId,
                                                    @RequestParam String message) {
        String resolvedSession = resolveSessionId(sessionId);
        if (!StringUtils.hasText(message)) {
            return Flux.just(ServerSentEvent.<String>builder()
                    .event("error")
                    .data("请输入有效的问题内容。")
                    .build());
        }
        log.info("[SSE] Stream request: sessionId={}", resolvedSession);
        return assistant.chatInStream(resolvedSession, message)
                .map(chunk -> ServerSentEvent.<String>builder()
                        .event("token")
                        .data(chunk)
                        .build())
                .concatWithValues(ServerSentEvent.<String>builder()
                        .event("done")
                        .data("[DONE]")
                        .build())
                .onErrorResume(ex -> {
                    log.error("[SSE] Stream failed: sessionId={}, error={}", resolvedSession, ex.getMessage(), ex);
                    return Flux.just(ServerSentEvent.<String>builder()
                            .event("error")
                            .data("请求失败：请检查 DEEPSEEK_API_KEY 配置或网络连接。")
                            .build());
                });
    }

    @GetMapping("/sessions/{sessionId}/memory")
    public MemorySnapshotResponse getMemorySnapshot(@PathVariable String sessionId) {
        String resolved = resolveSessionId(sessionId);
        List<MemoryEntry> entries = chatMemoryStore.getMessages(resolved).stream()
                .map(this::toMemoryEntry)
                .toList();
        return new MemorySnapshotResponse(resolved, entries.size(), maxMessages, entries);
    }

    @DeleteMapping("/sessions/{sessionId}/memory")
    public Map<String, Object> clearMemory(@PathVariable String sessionId) {
        String resolved = resolveSessionId(sessionId);
        chatMemoryStore.deleteMessages(resolved);
        log.info("[Memory] Cleared session memory: sessionId={}", resolved);
        return Map.of("success", true, "sessionId", resolved);
    }

    private String resolveSessionId(String sessionId) {
        return StringUtils.hasText(sessionId) ? sessionId.trim() : DEFAULT_SESSION_ID;
    }

    private MemoryEntry toMemoryEntry(ChatMessage message) {
        if (message instanceof SystemMessage m) {
            return new MemoryEntry("system", null, "System Prompt (" + m.text().length() + " chars)");
        }
        if (message instanceof UserMessage m) {
            return new MemoryEntry("user", null, m.singleText());
        }
        if (message instanceof AiMessage m) {
            if (m.hasToolExecutionRequests()) {
                String toolSummary = m.toolExecutionRequests().stream()
                        .map(req -> req.name() + "(" + req.arguments() + ")")
                        .collect(Collectors.joining(", "));
                String firstTool = m.toolExecutionRequests().stream()
                        .findFirst()
                        .map(ToolExecutionRequest::name)
                        .orElse("tool");
                return new MemoryEntry("tool_call", firstTool, toolSummary);
            }
            return new MemoryEntry("assistant", null, m.text() == null ? "" : m.text());
        }
        if (message instanceof ToolExecutionResultMessage m) {
            return new MemoryEntry("tool_result", m.toolName(), m.text());
        }
        return new MemoryEntry("unknown", null, message.toString());
    }
}
