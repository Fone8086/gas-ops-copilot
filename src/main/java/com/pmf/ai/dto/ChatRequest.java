package com.pmf.ai.dto;

import lombok.Data;

/**
 * 同步对话接口请求体（供核心营收系统 OpenFeign 远程调用）。
 */
@Data
public class ChatRequest {

    /** 坐席或客户标识（可选，用于审计日志追踪） */
    private String userId;

    /** 会话标识，用于多轮上下文隔离；为空时默认使用 "anonymous" */
    private String sessionId;

    /** 用户当前输入消息（必填） */
    private String message;
}
