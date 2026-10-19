package com.aimop.dto;

import lombok.Data;

import java.io.Serializable;


@Data
public class LoginUser implements Serializable {

    private static final long serializableUID = 1L;

    private Long userId;

    private String userName;

    private String nickName;

    public LoginUser(Long userId, String userName, String nickName) {
        this.userId = userId;
        this.userName = userName;
        this.nickName = nickName;
    }
}
