package com.aimop.common.util;


import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;


/**
 * JWT 工具类
 *
 * <p><b>【JWT 是什么】</b>
 * 一段三截 Base64 字符串，用点隔开：
 * <pre>
 * eyJhbGciOiJIUzI1NiJ9.eyJ1aWQiOjEsInVzZXJuYW1lIjoiYWRtaW4ifQ.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c
 *   └─── Header ──┘          └──────── Payload ────────┘                └─── Signature ───┘
 * </pre>
 * <ul>
 *   <li><b>Header</b>：算法声明，如 {"alg":"HS512"}</li>
 *   <li><b>Payload</b>：真正的内容，Base64 编码不是加密，<b>不能放密码</b></li>
 *   <li><b>Signature</b>：用密钥对前两段算出的签名，保证内容没被篡改</li>
 * </ul>
 *
 * <p><b>【服务端验签流程】</b>
 * <pre>
 * 1. 拿到 token 拆成三段
 * 2. 用同一个密钥重算签名（Header + Payload → 新签名）
 * 3. 对比：新签名 == token 里的签名？
 *      不等 → 被篡改 → 拒绝
 *      相等 → 继续检查 exp
 * 4. exp 没过期 → 从 payload 取 userId，身份可信
 * </pre>
 * <b>全程没有任何数据库查询</b>，这就是「无状态」。
 *
 * <p><b>【为什么做成分享的 Spring Bean 而不是静态工具类？】</b>
 * 因为密钥和过期时间从配置读（@Value 注入），静态类没法用 Spring 的依赖注入。
 */
@Slf4j
@Component
public class JwtUtil {


    /**
     * 从环境变量中取出密钥
     */
    @Value("${jwt.secret}")
    private String jwtSecret;

    /**
     * 读取 accessToken 有效时间 单位毫秒 10分钟吧
     */
    @Value("${jwt.access-token-expir:600000}")
    private Long accessTokenExpire;

    /**
     * 读取 refreshToken accessToken可刷新时间 单位毫秒 先设置7天
     */
    @Value("${jwt.refresh-token-expire:604800000}")
    private Long refreshTokenExpire;

    /**
     * 定义一个tokenType 使用在payload claim中 用于区分 accessToken 还是 refreshToken
     */
    private static final String CLAIM_TOKEN_TYPE = "tokenType";

    /**
     * 定义一些用户信息 切记不能包含密码等敏感信息,因为jwt是Base64编码 并不是加密
     * 所有人都可以轻松解密
     */
    //  用户名称
    private static final String CLAIM_USERNAME = "username";
    //  用户昵称
    private static final String CLAIM_NICKNAME = "nickname";

    /**
     * 定义好token的两种类型 目前只有两种
     */
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";

    /**
     * 提供一个获取密钥的方法
     */
    private SecretKey getSignKey(){
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 这是构建Token的公共方法
     * @param userId    用户id
     * @param username  用户名称
     * @param nickname  用户昵称
     * @param tokenType token类型:access refresh
     * @param expireMillis  过期时间 毫秒
     * @return 构建好的token信息
     */
    private String buildToken(Long userId,String username,String nickname,String tokenType, String expireMillis){
        //  过期时间
        Date now = new Date();
        Date expireAt = new Date(now.getTime() + expireMillis);

        //  组装jwt需要的声明
        Map<String, Object> claims = new HashMap<>();
        //  sub是标准字段 用来放用户Id
        claims.put("sub",String.valueOf(userId));
        claims.put(CLAIM_USERNAME,username);
        claims.put(CLAIM_NICKNAME, nickname);
        claims.put(CLAIM_TOKEN_TYPE, tokenType);
        //  jti 是 token 唯一标识，登出时把它加入 Redis 黑名单要用
        claims.put("jti", UUID.randomUUID().toString().replace("-",""));

        return Jwts.builder()// 指定签名算法，HS512 最安全
                .header().add("alg", "HS512").and()
                // 设置 payload
                .claims(claims)
                // 签发时间和过期时间
                .issuedAt(now)
                .expiration(expireAt)
                // 用密钥签名（最后一个参数）
                .signWith(getSignKey())
                // 序列化成三段 Base64 用点连接
                .compact();

    }
}