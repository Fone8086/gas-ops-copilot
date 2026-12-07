package com.pmf.ai.tool;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 燃气运营知识库检索工具（Agentic RAG）。
 *
 * <p>以工具形式接入 AI Service，由模型在推理阶段自主判断是否需要触发向量检索，
 * 避免对纯实时账单查询或寒暄请求产生不必要的检索延迟与上下文噪声。</p>
 *
 * <p><strong>数据脱敏声明：</strong>当前内置知识文档（{@code resources/knowledge/*.md}）
 * 为脱敏后的通用燃气营业厅标准业务规范示例，用于演示离线切片与语义检索链路。</p>
 */
@Slf4j
@Component
public class GasKnowledgeBaseTools {

    private final ContentRetriever contentRetriever;

    public GasKnowledgeBaseTools(ContentRetriever contentRetriever) {
        this.contentRetriever = contentRetriever;
    }

    @Tool("检索燃气营业厅业务规范知识库，用于查询阶梯收费标准、报装通气流程、缴费充值方式、物联网表关阀恢复、安检周期、计划停气、表具异常排查、用气安全应急规范及营业网点等静态规则。")
    public String queryKnowledgeBase(@P("需要检索的业务问题或核心关键词") String question) {
        log.info("[Tool] queryKnowledgeBase invoked: question={}", question);
        if (question == null || question.isBlank()) {
            return "未提供有效的检索问题，请补充具体业务咨询内容。";
        }

        List<Content> contents = contentRetriever.retrieve(Query.from(question));
        log.info("[RAG] Retrieved {} segment(s) for query: {}", contents.size(), question);

        if (contents.isEmpty()) {
            return "知识库中未检索到与该问题高度匹配的规范条目，请勿自行编造，建议提示坐席核对最新内部公告或转接人工专家支持。";
        }

        StringBuilder sb = new StringBuilder("知识库命中规范（按语义相关度降序）：\n");
        for (int i = 0; i < contents.size(); i++) {
            String text = contents.get(i).textSegment().text().trim();
            sb.append(i + 1).append(". ").append(text).append("\n");
        }
        return sb.toString();
    }
}
