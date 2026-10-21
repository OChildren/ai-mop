package com.aimop.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LogoutDTO {

    @NotBlank(message = "accessToken 不能为空")
    private String accessToken;

    @NotBlank(message = "refreshToken 不能为空")
    private String refreshToken;
}
