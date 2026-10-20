package com.aimop.mapper;

import com.aimop.entity.User;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户Mapper
 *
 * <p>【继承 BaseMapper 后自动获得的方法】
 * <pre>
 * insert(entity)                插入
 * deleteById(id)                删除（配合 @TableLogic 变成逻辑删除）
 * updateById(entity)            更新
 * selectById(id)                按主键查
 * selectList(wrapper)           条件查询
 * selectPage(page, wrapper)     分页查询
 * selectCount(wrapper)          统计
 * </pre>
 *
 * <p>【M1 阶段不需要写任何方法】
 * 登录接口只需要「按用户名查用户」，selectOne(wrapper) 就能搞定。
 * 等到需要复杂查询（多表联查、统计）时再写方法和 XML。
 *
 * <p>【为什么 @Mapper 可以不写】
 * 启动类上有 @MapperScan("com.aimop.mapper")，会扫描这个包。
 * 不写 @Mapper 也能注册成 Bean。
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
