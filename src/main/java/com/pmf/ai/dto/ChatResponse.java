package com.pmf.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 同步对话接口统一响应体。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponse {

    private boolean success;
    private String reply;
    private String errorMsg;

    public static ChatResponse ok(String reply) {
        return new ChatResponse(true, reply, null);
    }

    public static ChatResponse fail(String errorMsg) {
        return new ChatResponse(false, null, errorMsg);
    }
}
