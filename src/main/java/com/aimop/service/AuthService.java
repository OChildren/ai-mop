package com.aimop.service;

import com.aimop.common.result.Result;
import com.aimop.dto.LoginDTO;
import com.aimop.dto.LoginResultVO;
import com.aimop.dto.LogoutDTO;

/**
 * 真实业务接口
 * 登录/登出/token刷新
 */
public interface AuthService {

    /**
     * 登录接口
     * @return 返回登录后的 accessToken refreshToken 和 expiresIn
     */
    Result<LoginResultVO> login(LoginDTO loginDto);

    /**
     * token刷新接口
     */
    Result<LoginResultVO> refresh(String token);

    /**
     * 登出接口
     */
    Result<String> logout(LogoutDTO logoutDTO);
}
