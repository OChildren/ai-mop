package com.aimop.service.impl;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.Result;
import com.aimop.common.result.ResultCode;
import com.aimop.common.util.JwtUtil;
import com.aimop.dto.*;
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
import org.springframework.util.StringUtils;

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
    @Value("${jwt.redis-blacklist-key}")
    private String jwtRedisBlacklistKey;


    /**
     * 从入参login中拿到 username ,用 username 去表里查询 密码,再用Spring security自己的方法进行密码比对
     */
    @Override
    public Result<LoginResultVO> login(LoginDTO loginDto) {
        //  拿到用户名
        String username = loginDto.getUsername();
        if (!StringUtils.hasText(username)){
            throw new BizException(ResultCode.PARAM_MISSING);
        }
        // 统一小写：MySQL utf8mb4 默认排序规则大小写不敏感，显式转小写让行为明确
        username = username.trim().toLowerCase();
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
    public Result<RefreshVO> refresh(RefreshDTO refreshDTO) {
        //  拿到refreshToken
        String refreshToken = refreshDTO.getRefreshToken();
        //  解析验签
        Claims claims = jwtUtil.parseToken(refreshToken);

        //  判断是不是 refresh 类型
        if (!jwtUtil.isTokenType(claims, JwtUtil.TYPE_REFRESH)) {
            log.info("刷新 accessToken 异常 | traceId={} | msg=Token类型异常,当前Token类型为={}", MDC.get("traceId"), jwtUtil.getTokenType(claims));
            throw new BizException(ResultCode.UNAUTHORIZED);
        }

        //  黑名单校验 登出后无法续签
        //  先拿取 jti
        String jti = jwtUtil.getJti(claims);
        if (stringRedisTemplate.hasKey(jwtRedisBlacklistKey + jti)) {
            log.info("RefreshToken已登出,拒绝刷新 | traceId={} | jti={}", MDC.get("traceId"), jti);
            throw new BizException(ResultCode.UNAUTHORIZED);
        }

        //  然后再签发
        //  我选择是查库,能及时判断出当前账号的状态,避免账号被冻结后,仍能访问业务接口最长长达7天
        Long userId = jwtUtil.getUserId(claims);
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getId, userId));
        //  多加一段判断,防止用户登录后,管理员将账号逻辑删除,导致user为空的场景
        if (user == null) {
            log.info("用户不存在或已删除,拒绝刷新 | traceId={} | userId={}", MDC.get("traceId"), userId);
            throw new BizException(ResultCode.USER_NOT_FOUND);
        }
        Integer status = user.getStatus();
        if (!Integer.valueOf(1).equals(status)) {
            //  账号状态异常
            log.info("该账号状态异常,拒绝刷新 | traceId={} | status={}", MDC.get("traceId"), status);
            throw new BizException(ResultCode.USER_STATUS_ERROR);
        }

        //  需要 Long userId, String userName, String nickName
        String accessToken = jwtUtil.generateAccessToken(user.getId(), user.getUsername(), user.getNickname());
        RefreshVO refreshVO = new RefreshVO();
        refreshVO.setAccessToken(accessToken);
        //  这里签发原refreshToken 而不签发新refreshToken 的原因是 防止用户无限期的访问业务
        refreshVO.setRefreshToken(refreshToken);
        refreshVO.setExpireIn(accessTokenExpire);
        return Result.success(refreshVO);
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
                stringRedisTemplate.opsForValue().set(jwtRedisBlacklistKey + jti, "1", remainingSeconds, TimeUnit.SECONDS);
                log.info("写入黑名单成功 | traceId={} | key={} | jti={}", MDC.get("traceId"), jwtRedisBlacklistKey + jti, jti);
            }
        } catch (JwtException e) {
            log.info("Token写入黑名单异常 | traceId={} | message={}", MDC.get("traceId"), e.getMessage());
        }

    }
}
