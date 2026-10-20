package com.aimop.controller;

import com.aimop.common.result.Result;
import com.aimop.entity.User;
import com.aimop.mapper.UserMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 测试一下Mybatis相关代码及配置
 */
@Slf4j
@RestController
@RequestMapping("/api/mybatis")
public class TestUserController {

    @Resource
    private UserMapper userMapper;

    @GetMapping("/testUser")
    public Result<List<User>> getUserList(){
        //  测试一下获取 t_user 表中的内容
        List<User> users = userMapper.selectList(null);
        return Result.success(users);
    }

}
