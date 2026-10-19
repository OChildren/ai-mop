package com.aimop.util;

import com.aimop.dto.LoginUser;

/**
 *   登录用户上下文（基于 ThreadLocal）
 *
 *   <p>【为什么需要它？】
 *   JwtAuthFilter 在请求入口解析出用户身份，业务代码在很深的地方（比如 Service 第 5 层）
 *   才需要用到用户 ID。如果靠方法参数层层传递，要改所有方法签名。
 *   存 ThreadLocal 后，业务代码直接静态调用即可，零侵入。
 *
 *   <p>【为什么不SecurityContextHolder？】
 *   我们没走 Spring Security 的认证流程，SecurityContext 里是空的。
 *   硬塞 UsernamePasswordAuthenticationToken 很啰嗦且别扭，
 *   所以自建一个，纯 Java 实现，不依赖 Security。
 *
 *   <p>【⚠️ 必须 clear 的原因】⚠️ 重点
 *   ThreadLocal 底层是"每个线程一份数据"，而 Tomcat 用线程池，线程用完不销毁。
 *   如果不清理：
 *   <pre>
 *   请求A（已登录）→ UserContext 存着 A 的 userId
 *   ↓ 异常导致 clear 没执行
 *   请求B（未登录）→ UserContext 里还是 A 的 userId
 *        ↓ 业务代码取到 userId = A
 *   → 用 A 的身份执行 B 的操作 → 🔴 越权，审计日志全错
 *   </pre>
 *   这不是"日志不好看"，是安全事故。
 *
 *   <p>【和 MDC 的关系】
 *   底层机制完全一样（都是 ThreadLocal + try-finally 清理），
 *   但危害更大：MDC 串号是日志问题，UserContext 串号是权限问题。
 *   这个类是用来存放用户信息的 方便后续业务代码获取用户信息
 */
//  使用final禁止实例化，工具类都是这么干的
public final class UserContext {

    public UserContext() {
    }

    //  用来存放当前线程的用户信息
    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();


    /**
     * 保存用户信息
     */
    public static void set(LoginUser loginUser){
        HOLDER.set(loginUser);
    }

    /**
     * 获取用户信息
     */
    public static LoginUser get(){
        return HOLDER.get();
    }

    /**
     * 快速获取用户Id
     */
    public static Long getUserId(){
        LoginUser loginUser = HOLDER.get();
        return loginUser == null ? null : loginUser.getUserId();
    }

    /**
     * 快速获取用户name
     */
    public static String getUserName(){
        LoginUser loginUser = HOLDER.get();
        return loginUser == null ? null : loginUser.getUserName();
    }

    /**
     * 判断是否登录
     */
    public static boolean isLogin(){
        //  不等于空说明登录了
        return HOLDER.get() != null;
    }

    /**
     * 提供清空的方法
     */
    public static void clean(){
        HOLDER.remove();
    }


}
