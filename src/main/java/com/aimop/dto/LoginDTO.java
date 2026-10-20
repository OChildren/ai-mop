package com.aimop.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginDTO {

    /**
     * 登录时候 由前端传入
     */
    @NotBlank(message = "用户名不能为空")
    private String username;

    /**
     * 登录时候 由前端传入
     */
    @NotBlank(message = "密码不能为空")
    private String password;
}
