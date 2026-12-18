package com.aimop.ai.rag.retrieve;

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
            VectorRetriever vectorRetriever,
            KeywordRetriever keywordRetriever,
            HybridRetriever hybridRetriever) {
        return switch (mode) {
            case "vector" -> vectorRetriever;
            case "keyword" -> keywordRetriever;
            default -> hybridRetriever;
        };
    }
}
