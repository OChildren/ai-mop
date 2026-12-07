package com.aimop.ai.model;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;

/**
 * 一次 chat 会产生多个 StreamChunk，不是一个。
 */
public record StreamChunk(String delta, boolean last) {

    /**
     * 紧凑构造器
     *
     * @param delta 流式片段
     * @param last  是否最后
     */
    public StreamChunk {
        //  校验delta不为null 因为""空字符串是合法的
        if (delta == null){
            throw new BizException(ResultCode.AI_SERVICE_UNAVAILABLE, "流式片段为空");
        }
    }

}
