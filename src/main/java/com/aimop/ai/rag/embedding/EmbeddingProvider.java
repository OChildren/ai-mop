package com.aimop.ai.rag.embedding;

import java.util.List;

public interface EmbeddingProvider {

    int dimension();

    float[] embed(String text);

    String name();

    /**
     * 批量向量化，返回顺序与入参一一对应；空入参返回空 List
     */
    List<float[]> embedBatch(List<String> texts);
}
