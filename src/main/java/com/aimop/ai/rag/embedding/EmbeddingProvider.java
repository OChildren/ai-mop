package com.aimop.ai.rag.embedding;

public interface EmbeddingProvider {

    int dimension();

    float[] embed(String text);

    String name();
}
