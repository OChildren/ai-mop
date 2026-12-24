package com.aimop.ai.rag.rerank;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;
import java.util.List;

@Slf4j
@Component
@ConditionalOnProperty(name = "rag.rerank.enabled", havingValue = "true")
public class SiliconFlowRerankProvider implements RerankProvider {
    private final String model;
    private final RestClient restClient;


    public SiliconFlowRerankProvider(
            @Value("${rerank.base-url}") String baseUrl,
            @Value("${rerank.api-key}") String apiKey,
            @Value("${rerank.model}") String model,
            @Value("${rerank.connect-timeout-ms}") int connectTimeout,
            @Value("${rerank.read-timeout-ms}") int readTimeout) {
        this.model = model;
        if (apiKey == null || apiKey.isBlank()) {
            throw new BizException(ResultCode.PARAM_INVALID, "未配置rerank的apikey");
        }
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json")
                .requestFactory(factory)
                .build();
    }

    @Override
    public double[] score(String query, List<String> documents) {
        // 0. 防御：query 空 / documents 空 → return new double[0]
        if (query == null || query.isBlank()) {
            log.warn("问题原文为空");
            return new double[0];
        }
        if (documents == null || documents.isEmpty()) {
            log.warn("候选块正文列表为空");
            return new double[0];
        }
        // 1. body：model、query、documents、return_documents=false、top_n=documents.size()
        HashMap<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("query", query);
        body.put("documents", documents);
        body.put("return_documents", false);
        body.put("top_n", documents.size());
        try {
            JsonNode response = restClient.post().uri("/rerank").body(body).retrieve().body(JsonNode.class);

            if (response == null) {
                log.warn("rerank响应为空");
                throw new BizException(
                        ResultCode.AI_SERVICE_UNAVAILABLE,
                        "rerank响应校验未通过"
                );
            }
            JsonNode results = response.at("/results");
            if (!results.isArray() || results.size() != documents.size()) {
                log.warn(
                        "rerank响应校验未通过, expected={}, actual={}",
                        documents.size(),
                        results.isArray() ? results.size() : -1
                );
                throw new BizException(
                        ResultCode.AI_SERVICE_UNAVAILABLE,
                        "rerank响应校验未通过"
                );
            }
            //  用来接收分数
            double[] scores = new double[documents.size()];
            boolean[] filled = new boolean[documents.size()];
            //    遍历 results：
            for (JsonNode item : results) {
                int index = item.path("index").asInt(-1);
                double s = item.path("relevance_score").asDouble(-1);
                if (index < 0 || index >= documents.size()) {
                    log.warn("traceId={} | rerank响应index异常 | index={}", MDC.get("traceId"), index);
                    throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "rerank响应index异常");
                }
                if (s < 0) {
                    log.warn("traceId={} | rerank响应relevance_score异常 | s={}", MDC.get("traceId"), s);
                    throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "rerank响应relevance_score异常");
                }
                if (filled[index]) {
                    log.warn("traceId={} | rerank响应filled异常,该index下filled已填充 | index={}", MDC.get("traceId"), index);
                    throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "rerank响应filled异常,该index下filled已填充");
                }
                scores[index] = s;
                filled[index] = true;
            }
            // 校验 filled 全为 true（没漏填），否则抛异常
            for (int i = 0; i < filled.length; i++) {
                if (!filled[i]) {
                    log.warn("traceId={} | documents未回填完整 | index={}", MDC.get("traceId"), i);
                    throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "documents未回填完整");
                }
            }
            return scores;
        } catch (RestClientException e) {
            log.warn("traceId={} | rerank服务异常:{}", MDC.get("traceId"), e.getMessage(), e);
            throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "精排过程出现异常:" + e.getMessage());
        }
    }

    @Override
    public String name() {
        return "siliconflow-rerank";
    }
}
