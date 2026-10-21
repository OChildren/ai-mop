package com.aimop.service.impl;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.Result;
import com.aimop.common.result.ResultCode;
import com.aimop.common.util.JwtUtil;
import com.aimop.dto.LoginDTO;
import com.aimop.dto.LoginResultVO;
import com.aimop.dto.LogoutDTO;
import com.aimop.entity.User;
import com.aimop.mapper.UserMapper;
import com.aimop.service.AuthService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    @Resource
    private UserMapper userMapper;
    @Resource
    private JwtUtil jwtUtil;
    @Resource
    private PasswordEncoder passwordEncoder;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Value("${jwt.access-token-expire}")
    private Long accessTokenExpire;


    /**
     * 从入参login中拿到 username ,用 username 去表里查询 密码,再用Spring security自己的方法进行密码比对
     */
    @Override
    public Result<LoginResultVO> login(LoginDTO loginDto) {
        //  拿到用户名
        String username = loginDto.getUsername();
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        //  用户不存在时也返回"用户名或密码错误"，防止攻击者枚举系统里有哪些用户名
        if (user == null) {
            //  没有查询到用户 返回用户或密码错误
            throw new BizException(ResultCode.USER_OR_PASSWORD_ERROR);
        }
        //  查询到了用户取出密码 进行与数据库密码的比对
        String passwordByDB = user.getPassword();
        //  用户输入的密码
        String passwordByUserInput = loginDto.getPassword();
        boolean matches = passwordEncoder.matches(passwordByUserInput, passwordByDB);
        if (!matches) {
            throw new BizException(ResultCode.USER_OR_PASSWORD_ERROR);
        }
        //  密码校验通过 校验账户是否正常
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            //  说明账号状态为异常
            log.warn("账号状态异常 | traceId={} | username={} | status={}", MDC.get("traceId"), username, user.getStatus());
            throw new BizException(ResultCode.USER_STATUS_ERROR);
        }
        //  账户状态正常 所有验证已完毕 开始签发token
        String nickname = user.getNickname();
        String accessToken = jwtUtil.generateAccessToken(user.getId(), username, nickname);
        String refreshToken = jwtUtil.generateRefreshToken(user.getId(), username, nickname);
        LoginResultVO loginResultVO = new LoginResultVO();
        loginResultVO.setAccessToken(accessToken);
        loginResultVO.setRefreshToken(refreshToken);
        //  单位ms 毫秒
        loginResultVO.setExpireIn(accessTokenExpire);
        return Result.success(loginResultVO);
    }

    @Override
    public Result<LoginResultVO> refresh(String token) {
        return null;
    }

    @Override
    public Result<String> logout(LogoutDTO logoutDTO) {
        String accessToken = logoutDTO.getAccessToken();
        String refreshToken = logoutDTO.getRefreshToken();
        //  防止 accessToken已过期 但refresh未过期时 点击退出登录的情况 加一个异常捕获,允许上面情况发生
        addTokenToBlacklist(refreshToken);
        addTokenToBlacklist(accessToken);
        return Result.success("退出成功");
    }

    private void addTokenToBlacklist(String token) {
        Claims claims;
        try {
            claims = jwtUtil.parseToken(token);
            //  token 唯一标识
            String jti = jwtUtil.getJti(claims);
            //  TTL 秒
            long remainingSeconds = jwtUtil.getRemainingSeconds(claims);
            if (remainingSeconds > 0) {
                stringRedisTemplate.opsForValue().set("jwt:blacklist:" + jti, "1", remainingSeconds, TimeUnit.SECONDS);
                log.info("登出成功 | traceId={} | key={} | jti={}", MDC.get("traceId"), "jwt:blacklist:" + jti, jti);
            }
        } catch (JwtException e) {
            log.info("Token写入黑名单异常 | traceId={} | message={}", MDC.get("traceId"), e.getMessage());
        }

    }
}
