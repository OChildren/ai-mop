package com.aimop.ai.structured;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import com.fasterxml.jackson.annotation.JsonAlias;

import java.util.List;

/**
 * 活动信息结构化
 *
 * @param approved   是否批准
 * @param riskLevel  风险等级
 * @param reasons    原因说明
 * @param suggestion 建议
 */
public record ActivityReviewResult(boolean approved, @JsonAlias("risk_level") String riskLevel, List<String> reasons, String suggestion) {

    public ActivityReviewResult {
        if (riskLevel == null || riskLevel.isBlank()) {
            throw new BizException(ResultCode.PARAM_INVALID, "riskLevel(风险等级)不能为空");
        }
        if (reasons == null || reasons.isEmpty()) {
            throw new BizException(ResultCode.PARAM_INVALID, "reasons(原因)不能为空");
        }
        if (suggestion == null || suggestion.isBlank()) {
            throw new BizException(ResultCode.PARAM_INVALID, "suggestion(建议)不能为空");
        }
        reasons = List.copyOf(reasons);
    }
}
