package com.aimop.ai.rag.eval;

import com.aimop.ai.rag.ask.RagAskService;
import com.aimop.ai.rag.model.RagAskRequest;
import com.aimop.ai.rag.model.RagAskResponse;
import com.aimop.ai.rag.store.VectorStore;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class RagEvalService {

    private static final int TOP_K = 3;
    private static final int ANSWER_PREVIEW_LIMIT = 100;
    private final RagAskService ragAskService;
    private final VectorStore vectorStore;

    public RagEvalService(RagAskService ragAskService, VectorStore vectorStore) {
        this.ragAskService = ragAskService;
        this.vectorStore = vectorStore;
    }

    public EvalReport run() {
        List<EvalReport.CaseResult> results = new ArrayList<>();
        int hitAt1 = 0;
        int hitAt3 = 0;
        int answerHit = 0;
        int groundedOk = 0;
        int refuseOk = 0;
        int negativeCount = 0;

        for (EvalCase c : EvalDataset.CASES) {
            RagAskResponse resp = ragAskService.ask(new RagAskRequest(c.question(), TOP_K));

            List<String> top3 = resp.hits().stream()
                    .map(RagAskResponse.Hit::chunkId)
                    .limit(TOP_K)
                    .toList();
            boolean caseHitAt1 = !top3.isEmpty()
                    && hasKeyword(vectorStore.contentOf(top3.get(0)), c.expectChunkKeywords());
            boolean caseHitAt3 = top3.stream()
                    .anyMatch(id -> hasKeyword(vectorStore.contentOf(id), c.expectChunkKeywords()));
            boolean caseAnswerHit = "MULTI".equals(c.type())
                    ? !c.expectAnswerKeywords().isEmpty()
                      && c.expectAnswerKeywords().stream().allMatch(resp.answer()::contains)
                    : c.expectAnswerKeywords().stream().anyMatch(resp.answer()::contains);
            boolean caseGroundedOk = resp.grounded() == c.expectGrounded();
            boolean negative = "NEGATIVE".equals(c.type());

            // 负例的正确表现是拒答：没引用任何资料块，且没被判为可采信
            boolean pass = negative
                    ? resp.citedChunkIds().isEmpty() && !resp.grounded()
                    : caseHitAt3 && caseAnswerHit && caseGroundedOk;

            if (negative) {
                negativeCount++;
                if (pass) {
                    refuseOk++;
                }
            } else {
                if (caseHitAt1) {
                    hitAt1++;
                }
                if (caseHitAt3) {
                    hitAt3++;
                }
                if (caseAnswerHit) {
                    answerHit++;
                }
            }
            if (caseGroundedOk) {
                groundedOk++;
            }

            String answer = resp.answer();
            if (answer.length() > ANSWER_PREVIEW_LIMIT) {
                answer = answer.substring(0, ANSWER_PREVIEW_LIMIT) + "...";
            }
            results.add(new EvalReport.CaseResult(
                    c.id(), c.type(), caseHitAt1, caseHitAt3, caseAnswerHit,
                    caseGroundedOk, pass, top3, answer));
        }

        Map<String, List<EvalReport.CaseResult>> grouped = results.stream()
                .collect(Collectors.groupingBy(EvalReport.CaseResult::type, TreeMap::new, Collectors.toList()));
        Map<String, EvalReport.TypeStat> byType = new TreeMap<>();
        grouped.forEach((type, list) -> byType.put(type, new EvalReport.TypeStat(
                list.size(),
                (int) list.stream().filter(EvalReport.CaseResult::hitAt3).count(),
                (int) list.stream().filter(EvalReport.CaseResult::answerHit).count())));

        return new EvalReport(
                results.size(), hitAt1, hitAt3, answerHit, groundedOk,
                refuseOk, negativeCount, byType, results);
    }

    /**
     * 正文里是否含任一关键词；统一转小写避免 BCrypt / bcrypt 漏判
     */
    private boolean hasKeyword(String text, List<String> keywords) {
        if (text == null || text.isBlank() || keywords == null || keywords.isEmpty()) {
            return false;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (String kw : keywords) {
            if (kw != null && !kw.isBlank() && lower.contains(kw.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}
