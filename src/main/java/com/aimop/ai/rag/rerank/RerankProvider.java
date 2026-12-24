package com.aimop.ai.rag.rerank;

import java.util.List;

/**
 * 精排打分器：对「问题 + 候选块正文」逐条打相关度分，分数越大越相关。
 * 与 EmbeddingProvider 的区别：embedding 把问题和块分开算向量（双塔），
 * reranker 把问题与块拼一起读（交叉编码器），更准但只能算少量候选。
 */
public interface RerankProvider {

    /**
     * 对候选文本打分。
     *
     * @param query     问题原文
     * @param documents 候选块正文列表
     * @return 与 documents 等长、下标对齐的分数数组：scores[i] = documents[i] 与 query 的相关度（0~1）
     */
    double[] score(String query, List<String> documents);

    /**
     * 提供商名，日志与排查用
     */
    String name();

}
