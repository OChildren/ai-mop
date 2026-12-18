package com.aimop.ai.rag.retrieve;

import com.aimop.ai.rag.DocumentChunk;
import com.aimop.ai.rag.store.SearchHit;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class HybridRetriever implements Retriever {
    // 每路先各拿前 20 个候选（原料）
    private static final int CANDIDATE_K = 20;
    // RRF 平滑常数
    private static final int RRF_K = 60;

    private final VectorRetriever vectorRetriever;
    private final KeywordRetriever keywordRetriever;

    public HybridRetriever(VectorRetriever vectorRetriever, KeywordRetriever keywordRetriever) {
        this.vectorRetriever = vectorRetriever;
        this.keywordRetriever = keywordRetriever;
    }

    @Override
    public List<SearchHit> retrieve(String question, int topK) {
        if (question == null || question.isBlank() || topK <= 0) {
            return List.of();
        }
        // 1. 两路各取候选：候选深度至少 CANDIDATE_K，且不小于 topK
        int candidateK = Math.max(CANDIDATE_K, topK);
        List<SearchHit> vectors = vectorRetriever.retrieve(question, candidateK);
        List<SearchHit> keywords = keywordRetriever.retrieve(question, candidateK);
        // 2. 按名次累加 RRF 分：同一块在两路都进榜，分相加
        Map<String, Double> rrfScores = new LinkedHashMap<>();
        Map<String, DocumentChunk> chunkById = new HashMap<>();
        for (List<SearchHit> list : List.of(vectors, keywords)) {
            for (int i = 0; i < list.size(); i++) {
                DocumentChunk chunk = list.get(i).documentChunk();
                int rank = i + 1;
                rrfScores.merge(chunk.chunkId(), 1.0 / (RRF_K + rank), Double::sum);
                chunkById.putIfAbsent(chunk.chunkId(), chunk);
            }
        }
        // 3. 按 RRF 分降序取前 topK
        List<SearchHit> hits = new ArrayList<>();
        for (Map.Entry<String, Double> e : rrfScores.entrySet()) {
            hits.add(new SearchHit(chunkById.get(e.getKey()), e.getValue()));
        }
        hits.sort(Comparator.comparingDouble(SearchHit::score).reversed());
        if (hits.isEmpty()) {
            return List.of();
        }
        return hits.size() <= topK ? hits : new ArrayList<>(hits.subList(0, topK));
    }
}
