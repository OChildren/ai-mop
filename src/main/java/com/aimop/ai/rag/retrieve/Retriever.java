package com.aimop.ai.rag.retrieve;

import com.aimop.ai.rag.store.SearchHit;

import java.util.List;

/**
 * 统一检索入口：问题原文进，按相关性降序的候选块出。
 * 三个实现可替换：纯向量 / 纯关键词 / 混合，当前用哪个由配置 rag.retrieval.mode 决定。
 */
public interface Retriever {
    List<SearchHit> retrieve(String question, int topK);
}
