package com.aimop.dto;

import lombok.Data;

@Data
public class LoginResultVO {
    /**
     * 登录成功后 返回accessToken
     */
    private String accessToken;
    /**
     * 登录成功后 返回refreshToken
     */
    private String refreshToken;
    /**
     * 登录成功后 返回该token过期时间 单位:毫秒
     */
    private Long expireIn;
}
