package com.aimop.ai.rag.eval;

import java.util.List;
import java.util.Map;

/**
 * 评测成绩单：一次评测跑完后的汇总数字 + 逐题明细。
 *
 * <p>职责：评测的【输出】，由 {@link RagEvalService#run()} 汇总 CaseResult 产生，
 * 经 POST /api/rag/eval 返回。它不产生新算法，只做计数。
 *
 * <p>分母约定：hitAt1 / hitAt3 / answerHit 只累计正例题，分母为 total - negativeCount；
 * groundedOk 统计全部题，分母为 total；refuseOk 的分母为 negativeCount。
 *
 * @param total          总题数，含负例，等于 cases.size()
 * @param hitAt1         正例中 hits[0] 的块正文含期望关键词的题数
 * @param hitAt3         正例中前 3 块任一块正文含期望关键词的题数
 * @param answerHit      正例中答案含期望关键词的题数
 * @param groundedOk     全部题中 resp.grounded() == expectGrounded 的题数
 * @param refuseOk       负例中真正拒答（citedChunkIds 为空且 !grounded）的题数
 * @param negativeCount  负例题数，也是拒答正确率的分母
 * @param byType         按 type 分组的统计，用来定位哪类题不行
 * @param cases          逐题明细，排查用
 */
public record EvalReport(
        int total, int hitAt1, int hitAt3, int answerHit, int groundedOk,
        int refuseOk, int negativeCount,
        Map<String, TypeStat> byType,
        List<CaseResult> cases
) {
    /**
     * 某一题型的分组统计。
     *
     * @param total     该题型的题数
     * @param hitAt3    该题型里前 3 块正文含期望关键词的题数
     * @param answerHit 该题型里答案含关键词的题数
     */
    public record TypeStat(int total, int hitAt3, int answerHit) {}

    /**
     * 单题判分结果：实际答卷与标准答案逐项比对的结果 + 排查线索。
     *
     * @param id              题号，从 EvalCase 照抄
     * @param type            题型，从 EvalCase 照抄
     * @param hitAt1          该题第 1 名的块正文是否含期望关键词
     * @param hitAt3          该题前 3 块任一块正文是否含期望关键词
     * @param answerHit       该题答案是否含期望关键词
     * @param groundedOk      该题 grounded 是否与期望一致
     * @param pass            该题是否整体通过：正例三关全过；负例 citedChunkIds 空且 !grounded
     * @param topChunkIds     实际召回的前 3 个 chunkId，排查「为什么没命中」
     * @param answer          实际回答，截断 100 字，排查「为什么没抽出来」
     */
    public record CaseResult(String id, String type, boolean hitAt1, boolean hitAt3,
                             boolean answerHit, boolean groundedOk, boolean pass,
                             List<String> topChunkIds, String answer) {}
}
