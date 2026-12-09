package com.aimop.ai.model;

import jakarta.validation.constraints.NotBlank;

public record SubmitRequest(
        @NotBlank(message = "业务类型不能为空") String bizType,
        @NotBlank(message = "输入提示词不能为空") String promptText) {
}
