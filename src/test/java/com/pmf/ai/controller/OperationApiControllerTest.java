package com.pmf.ai.controller;

import com.pmf.ai.assistant.OperationAssistant;
import com.pmf.ai.config.AiProperties;
import com.pmf.ai.dto.ChatRequest;
import com.pmf.ai.dto.ChatResponse;
import com.pmf.ai.dto.MemorySnapshotResponse;
import com.pmf.ai.memory.ExpiringChatMemoryStore;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OperationApiControllerTest {

    private OperationAssistant assistant;
    private ExpiringChatMemoryStore memoryStore;
    private OperationApiController controller;

    @BeforeEach
    void setUp() {
        assistant = Mockito.mock(OperationAssistant.class);
        memoryStore = new ExpiringChatMemoryStore(Duration.ofMinutes(30), 100);
        AiProperties properties = new AiProperties();
        controller = new OperationApiController(assistant, memoryStore, properties);
    }

    @Test
    void chat_shouldRejectBlankMessage() {
        ChatRequest req = new ChatRequest();
        req.setMessage("   ");

        ChatResponse resp = controller.chat(req);

        assertThat(resp.isSuccess()).isFalse();
        assertThat(resp.getErrorMsg()).contains("message");
    }

    @Test
    void chat_shouldFallbackToAnonymousSessionWhenSessionIdMissing() {
        when(assistant.chat("anonymous", "查询1001")).thenReturn("客户1001账户正常");

        ChatRequest req = new ChatRequest();
        req.setMessage("查询1001");

        ChatResponse resp = controller.chat(req);

        assertThat(resp.isSuccess()).isTrue();
        assertThat(resp.getReply()).isEqualTo("客户1001账户正常");
        verify(assistant).chat("anonymous", "查询1001");
    }

    @Test
    void memorySnapshot_shouldFormatToolCallsAndClearCleanly() {
        ToolExecutionRequest toolReq = ToolExecutionRequest.builder()
                .id("call-1")
                .name("queryCustomerAccount")
                .arguments("{\"customerId\":\"1002\"}")
                .build();

        memoryStore.updateMessages("desk-1", List.of(
                SystemMessage.from("system rules"),
                UserMessage.from("查客户1002"),
                AiMessage.from(toolReq),
                ToolExecutionResultMessage.from(toolReq, "账户状态=欠费停气"),
                AiMessage.from("客户1002当前欠费停气。")
        ));

        MemorySnapshotResponse snapshot = controller.getMemorySnapshot("desk-1");

        assertThat(snapshot.getCurrentCount()).isEqualTo(5);
        assertThat(snapshot.getMaxMessages()).isEqualTo(21);
        assertThat(snapshot.getMessages())
                .extracting(MemorySnapshotResponse.MemoryEntry::getRole)
                .containsExactly("system", "user", "tool_call", "tool_result", "assistant");
        assertThat(snapshot.getMessages().get(2).getToolName()).isEqualTo("queryCustomerAccount");

        controller.clearMemory("desk-1");
        assertThat(controller.getMemorySnapshot("desk-1").getCurrentCount()).isZero();
    }
}
