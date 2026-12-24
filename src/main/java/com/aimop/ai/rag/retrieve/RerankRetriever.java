package com.aimop.ai.rag.retrieve;

import com.aimop.ai.rag.rerank.RerankProvider;
import com.aimop.ai.rag.store.SearchHit;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Component
@ConditionalOnProperty(name = "rag.rerank.enabled", havingValue = "true")
public class RerankRetriever implements Retriever {

    // 召回器：给出候选块，自带 RRF 排序
    private final HybridRetriever hybridRetriever;
    // 打分器：只给分，不排序不截断
    private final RerankProvider rerankProvider;
    // 精排候选深度，默认 20，可调
    private final int candidateK;

    public RerankRetriever(
            HybridRetriever hybridRetriever,
            RerankProvider rerankProvider,
            @Value("${rag.rerank.candidate-k:20}") int candidateK) {
        this.hybridRetriever = hybridRetriever;
        this.rerankProvider = rerankProvider;
        this.candidateK = candidateK;
    }


    @Override
    public List<SearchHit> retrieve(String question, int topK) {
        if (question == null || question.isBlank()) {
            log.warn("question为空");
            return List.of();
        }
        if (topK <= 0) {
            log.warn("topK无意义");
            return List.of();
        }
        //  获取默认配置或传入topK谁更大
        int depth = Math.max(candidateK, topK);
        List<SearchHit> candidates = hybridRetriever.retrieve(question, depth);
        if (candidates == null || candidates.isEmpty()) {
            log.warn("candidates 为空");
            return List.of();
        }
        //  拿到文本
        List<String> docs = candidates.stream().map(h -> h.documentChunk().content()).toList();
        //  rerank排序
        double[] scores = rerankProvider.score(question, docs);
        if (scores.length != candidates.size()) {
            //  精排与候选数量不一致
            log.warn("traceId={} | 精排分数数量与候选数不一致 | scores={} | candidates={}", MDC.get("traceId"), scores.length, candidates.size());
            throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "精排分数数量与候选数不一致");
        }
        ArrayList<SearchHit> hits = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            // 因为 rerankProvider.score 中做了与原数组下标关系对应的工作,所以可以直接使用
            hits.add(new SearchHit(candidates.get(i).documentChunk(), scores[i]));
        }
        //  从高到低排序
        hits.sort(Comparator.comparingDouble(SearchHit::score).reversed());
        if (hits.size() <= topK){
            return hits;
        }
        return new ArrayList<>(hits.subList(0, topK));
    }
}
