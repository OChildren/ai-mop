package com.aimop.service.impl;

import com.aimop.common.exception.BizException;
import com.aimop.common.result.Result;
import com.aimop.common.result.ResultCode;
import com.aimop.dto.LoginDTO;
import com.aimop.dto.LoginResultVO;
import com.aimop.entity.User;
import com.aimop.mapper.UserMapper;
import com.aimop.service.AuthService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    @Resource
    private UserMapper userMapper;


    /**
     * 从入参login中拿到 username ,用 username 去表里查询 密码,再用Spring security自己的方法进行密码比对
     */
    @Override
    public Result<LoginResultVO> login(LoginDTO loginDto) {
        try {
            //  拿到用户名
            String username = loginDto.getUsername();
            Map<String, Object> userSelectMap = new HashMap<>();
            userSelectMap.put("username", username);
            List<User> users = userMapper.selectByMap(userSelectMap);
            //  由于username是唯一的,所以不为空的话 取第一条就行
            if (CollectionUtils.isEmpty(users)) {
                //  没有查询到用户 返回用户未找到
                throw new BizException(ResultCode.USER_NOT_FOUND);
            }
            //  查询到了用户取出密码 进行与数据库密码的比对
            String passwordByDB = users.get(0).getPassword();
            //  用户输入的密码
            String passwordByUserInput = loginDto.getPassword();
            BCryptPasswordEncoder bCryptPasswordEncoder = new BCryptPasswordEncoder();
            boolean matches = bCryptPasswordEncoder.matches(passwordByUserInput, passwordByDB);
            if (!matches){
                throw new BizException(ResultCode.USER_OR_PASSWORD_ERROR);
            }
            //  密码校验通过 校验账户是否正常


            return null;

        } catch (BizException e) {
            log.warn("登录失败 | traceId={} | msg={}",MDC.get("traceId"),e.getMessage());
            return Result.fail(e.getResultCode());
        } catch (Exception e) {
            log.error("登录系统异常 | traceId={} | errorMsg={}", MDC.get("traceId"), e.getMessage(), e);
            return Result.fail(ResultCode.SYSTEM_ERROR);
        }
    }

    @Override
    public Result<LoginResultVO> refresh(String token) {
        return null;
    }

    @Override
    public Result<String> logout(String token) {
        return null;
    }
}
