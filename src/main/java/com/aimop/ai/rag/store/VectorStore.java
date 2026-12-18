package com.aimop.ai.rag.store;

import com.aimop.ai.rag.DocumentChunk;

import java.util.List;

public interface VectorStore {

    /**
     * 添加 文本与向量的绑定关系
     *
     * @param documentChunk 文本内容
     * @param vector        向量
     */
    void add(DocumentChunk documentChunk, float[] vector);

    /**
     * 通过向量查询内容
     *
     * @param queryVector 查询的内容
     * @param k           top-k
     * @return k个最相似的内容
     */
    List<SearchHit> search(float[] queryVector, int k);

    int size();

    /**
     * 按 chunkId 取块正文，评测判分用；找不到返回空串
     *
     * @param chunkId 块编号
     * @return 块正文，未找到返回 ""
     */
    String contentOf(String chunkId);


    /**
     * 返回库中全部块（拷贝），供关键词检索遍历；空库返回空 List
     */
    List<DocumentChunk> chunks();


}
