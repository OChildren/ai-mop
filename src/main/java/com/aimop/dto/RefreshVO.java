package com.aimop.dto;

import lombok.Data;

@Data
public class RefreshVO {
    private String accessToken;
    private String refreshToken;
    //  过期时长 毫秒
    private Long expireIn;
}
