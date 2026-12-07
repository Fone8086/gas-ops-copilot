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
 * （BGE-small-zh-v1.5 量化模型）后写入向量库。生产集群环境中可将 {@link InMemoryEmbeddingStore}
 * 平滑替换为 Elasticsearch（dense_vector）/ Milvus / pgvector。</p>
 */
@Slf4j
@Configuration
public class RagConfig {

    @Bean
    public EmbeddingModel embeddingModel() {
        return new BgeSmallZhV15QuantizedEmbeddingModel();
    }

    @Bean
    public EmbeddingStore<TextSegment> embeddingStore(EmbeddingModel embeddingModel,
                                                      AiProperties properties) throws Exception {
        AiProperties.Rag rag = properties.getRag();
        EmbeddingStore<TextSegment> store = new InMemoryEmbeddingStore<>();

        List<Document> documents = loadKnowledgeDocuments(rag.getKnowledgePattern());
        if (documents.isEmpty()) {
            log.warn("No knowledge documents matched pattern [{}]; RAG store initialized empty.", rag.getKnowledgePattern());
            return store;
        }

        DocumentSplitter splitter = DocumentSplitters.recursive(rag.getChunkSize(), rag.getChunkOverlap());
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
                                             EmbeddingModel embeddingModel,
                                             AiProperties properties) {
        AiProperties.Rag rag = properties.getRag();
        return EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .maxResults(rag.getMaxResults())
                .minScore(rag.getMinScore())
                .build();
    }

    private List<Document> loadKnowledgeDocuments(String pattern) throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources(pattern);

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
