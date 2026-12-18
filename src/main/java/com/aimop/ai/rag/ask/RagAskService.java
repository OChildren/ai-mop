package com.aimop.ai.rag.ask;

import com.aimop.ai.model.LlmMessage;
import com.aimop.ai.model.LlmRequest;
import com.aimop.ai.model.LlmResult;
import com.aimop.ai.provider.LlmProvider;
import com.aimop.ai.rag.model.RagAnswer;
import com.aimop.ai.rag.model.RagAskRequest;
import com.aimop.ai.rag.model.RagAskResponse;
import com.aimop.ai.rag.prompt.RagAnswerParser;
import com.aimop.ai.rag.prompt.RagPromptBuilder;
import com.aimop.ai.rag.retrieve.Retriever;
import com.aimop.ai.rag.store.SearchHit;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class RagAskService {

    private static final int DEFAULT_TOP_K = 5;
    private static final int MAX_TOP_K = 20;
    private static final double TEMPERATURE = 0.1D;

    private final Retriever retriever;
    private final RagPromptBuilder promptBuilder;
    private final LlmProvider llmProvider;
    private final RagAnswerParser answerParser;
    private final String model;

    public RagAskService(
            Retriever retriever,
            RagPromptBuilder promptBuilder,
            LlmProvider llmProvider,
            RagAnswerParser answerParser,
            @Value("${llm.model}") String model) {
        this.retriever = retriever;
        this.promptBuilder = promptBuilder;
        this.llmProvider = llmProvider;
        this.answerParser = answerParser;
        this.model = model;
    }

    public RagAskResponse ask(RagAskRequest request) {
        //  入参校验
        if (request == null || request.question() == null || request.question().isBlank()) {
            throw new BizException(ResultCode.PARAM_INVALID, "question不能为空");
        }
        Integer topK = request.topK();
        if (topK == null) {
            topK = DEFAULT_TOP_K;
        }
        if (topK < 1 || topK > MAX_TOP_K) {
            throw new BizException(ResultCode.PARAM_INVALID, "topK取值范围为:1-" + MAX_TOP_K);
        }
        String question = request.question();
        //  检索（按 rag.retrieval.mode 决定：vector / keyword / hybrid）
        List<SearchHit> hits = retriever.retrieve(question, topK);
        //  按照约定好的模板进行 prompt 结构和内容的组装
        List<LlmMessage> messages = promptBuilder.build(question, hits);
        //  将结构化的prompt内容送到大模型
        LlmResult result = llmProvider.chat(new LlmRequest(model, messages, TEMPERATURE));
        RagAnswer answer = answerParser.parse(result.content());
        Set<String> allowedIds = new HashSet<>();
        ArrayList<RagAskResponse.Hit> resultHits = new ArrayList<>();
        if (hits != null && !hits.isEmpty()) {
            for (SearchHit s : hits) {
                allowedIds.add(s.documentChunk().chunkId());
                resultHits.add(new RagAskResponse.Hit(
                        s.documentChunk().chunkId(),
                        s.documentChunk().source(),
                        s.score(),
                        s.documentChunk().seq(),
                        s.documentChunk().content()
                ));
            }
        }
        List<String> validIds = answer.validCitations(allowedIds);
        boolean grounded = answer.isGrounded(allowedIds);
        return new RagAskResponse(
                answer.answer(),
                validIds,
                answer.confidence(),
                grounded,
                resultHits,
                result.model(),
                result.promptTokens(),
                result.completionTokens(),
                result.degraded()
        );
    }
}
