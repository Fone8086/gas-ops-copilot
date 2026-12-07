package com.pmf.ai.config;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.bgesmallzhv15q.BgeSmallZhV15QuantizedEmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * RAG 知识库索引与检索配置。
 *
 * <p>应用启动时自动加载 classpath 下的业务知识文档，经递归切片与本地 ONNX 中文向量化
 * （BGE-small-zh-v1.5 量化模型）后写入向量库。生产环境可将 {@link InMemoryEmbeddingStore}
 * 替换为 Milvus / pgvector / Redis Stack。</p>
 */
@Slf4j
@Configuration
public class RagConfig {

    @Value("${ai.rag.knowledge-pattern:classpath*:knowledge/*.md}")
    private String knowledgePattern;

    @Value("${ai.rag.chunk-size:180}")
    private int chunkSize;

    @Value("${ai.rag.chunk-overlap:30}")
    private int chunkOverlap;

    @Value("${ai.rag.max-results:3}")
    private int maxResults;

    @Value("${ai.rag.min-score:0.72}")
    private double minScore;

    @Bean
    public EmbeddingModel embeddingModel() {
        return new BgeSmallZhV15QuantizedEmbeddingModel();
    }

    @Bean
    public EmbeddingStore<TextSegment> embeddingStore(EmbeddingModel embeddingModel) throws Exception {
        EmbeddingStore<TextSegment> store = new InMemoryEmbeddingStore<>();

        List<Document> documents = loadKnowledgeDocuments();
        if (documents.isEmpty()) {
            log.warn("No knowledge documents matched pattern [{}]; RAG store initialized empty.", knowledgePattern);
            return store;
        }

        DocumentSplitter splitter = DocumentSplitters.recursive(chunkSize, chunkOverlap);
        List<TextSegment> segments = new ArrayList<>();
        for (Document document : documents) {
            segments.addAll(splitter.split(document));
        }

        List<Embedding> embeddings = embeddingModel.embedAll(segments).content();
        store.addAll(embeddings, segments);

        log.info("Knowledge base indexed: {} document(s), {} segment(s).", documents.size(), segments.size());
        return store;
    }

    @Bean
    public ContentRetriever contentRetriever(EmbeddingStore<TextSegment> embeddingStore,
                                             EmbeddingModel embeddingModel) {
        return EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .maxResults(maxResults)
                .minScore(minScore)
                .build();
    }

    private List<Document> loadKnowledgeDocuments() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources(knowledgePattern);

        List<Document> documents = new ArrayList<>();
        for (Resource resource : resources) {
            String text = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!text.isBlank()) {
                documents.add(Document.from(text));
            }
        }
        return documents;
    }
}
