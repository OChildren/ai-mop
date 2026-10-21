package com.aimop.controller;

import com.aimop.common.result.Result;
import com.aimop.dto.LoginDTO;
import com.aimop.dto.LoginResultVO;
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
}
