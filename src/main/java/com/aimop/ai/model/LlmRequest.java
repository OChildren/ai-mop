package com.aimop.ai.model;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import jodd.util.StringUtil;

import java.util.List;

/**
 * 一次调用输入
 * @param model
 * @param messages
 * @param temperature
 */
public record LlmRequest(String model, List<LlmMessage> messages, Double temperature) {

    public LlmRequest{
        if (messages == null || messages.isEmpty()){
            throw new BizException(ResultCode.PARAM_INVALID, "message参数不能为空");
        }
        if (temperature == null){
            throw new BizException(ResultCode.PARAM_INVALID, "temperature参数不能为空");
        }
        if (StringUtil.isEmpty(model)){
            throw new BizException(ResultCode.PARAM_INVALID, "model参数不能为空");
        }
    }
}
