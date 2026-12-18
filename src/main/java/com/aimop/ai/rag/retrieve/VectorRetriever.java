package com.aimop.ai.rag.retrieve;

import com.aimop.ai.rag.embedding.EmbeddingProvider;
import com.aimop.ai.rag.store.SearchHit;
import com.aimop.ai.rag.store.VectorStore;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class VectorRetriever implements Retriever{

    private final EmbeddingProvider embeddingProvider;
    private final VectorStore vectorStore;

    public VectorRetriever(EmbeddingProvider embeddingProvider, VectorStore vectorStore) {
        this.embeddingProvider = embeddingProvider;
        this.vectorStore = vectorStore;
    }

    @Override
    public List<SearchHit> retrieve(String question, int topK) {
        if (question == null || question.isBlank() || topK <= 0) {
            return List.of();
        }
        float[] queryVector = embeddingProvider.embed(question);
        return vectorStore.search(queryVector, topK);
    }
}
