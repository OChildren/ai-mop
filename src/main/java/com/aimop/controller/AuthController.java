package com.aimop.controller;

import com.aimop.common.result.Result;
import com.aimop.dto.*;
import com.aimop.service.AuthService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Resource
    private AuthService authService;

    /**
     * 登录接口
     * @return LoginResultVO accessToken refreshToken expireIn
     */
    @PostMapping("/login")
    public Result<LoginResultVO> login(@Valid @RequestBody LoginDTO loginDTO){
        return authService.login(loginDTO);
    }

    /**
     * 登出接口
     * @return 登出结果
     */
    @PostMapping("/logout")
    public Result<String> logout(@Valid @RequestBody LogoutDTO logoutDTO){
        return authService.logout(logoutDTO);
    }


    @PostMapping("/refresh")
    public Result<RefreshVO> refresh(@Valid @RequestBody RefreshDTO refreshDTO){
        return authService.refresh(refreshDTO);
    }
}
