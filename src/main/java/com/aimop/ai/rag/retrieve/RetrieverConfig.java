package com.aimop.ai.rag.retrieve;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * 决定 RagAskService 实际注入哪个检索实现。
 * 三个 @Component 都实现了 Retriever，用 @Primary 消除多候选歧义。
 */
@Configuration
public class RetrieverConfig {

    /**
     * @param mode rag.retrieval.mode：vector=纯向量 / keyword=纯关键词 / 其他=hybrid
     */
    @Bean
    @Primary
    public Retriever activeRetriever(
            @Value("${rag.retrieval.mode:hybrid}") String mode,
            @Value("${rag.rerank.enabled:false}") boolean rerankEnabled,
            VectorRetriever vectorRetriever,
            KeywordRetriever keywordRetriever,
            HybridRetriever hybridRetriever,
            ObjectProvider<RerankRetriever> rerankRetrieverProvider) {
        // 开关打开且精排 bean 存在 → 用精排（它内部仍走 hybrid 召回）
        if (rerankEnabled) {
            RerankRetriever rr = rerankRetrieverProvider.getIfAvailable();
            if (rr != null) {
                return rr;
            }
        }
        return switch (mode) {
            case "vector" -> vectorRetriever;
            case "keyword" -> keywordRetriever;
            default -> hybridRetriever;
        };
    }
}
