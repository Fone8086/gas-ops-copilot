package com.pmf.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 会话上下文窗口快照（用于前端调试与多轮对话链路可视化）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MemorySnapshotResponse {

    private String sessionId;
    private int currentCount;
    private int maxMessages;
    private List<MemoryEntry> messages;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MemoryEntry {
        /** system | user | assistant | tool_call | tool_result */
        private String role;
        /** 工具名称（仅 tool_call / tool_result 时非空） */
        private String toolName;
        /** 消息内容摘要 */
        private String content;
    }
}
