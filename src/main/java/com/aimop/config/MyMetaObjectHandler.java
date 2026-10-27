package com.aimop.config;


import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 由于实体字段里面使用了fill = FiledFill.INSERT 等 需要自动填充的内容 所以要配合该类使用
 * 告诉mybatis-plus该如何进行自动填充
 *  MyBatis-Plus 字段自动填充处理器
 *
 *  <p>【为什么需要这个类】
 *  实体里用 @TableField(fill = FieldFill.INSERT) 声明了"这个字段要自动填"，
 *  但具体怎么填（比如"填当前时间"还是"填当前用户"）要在这里实现。
 *  两者配合才生效。
 *
 *  <p>【典型用途】
 *  <ul>
 *    <li>createTime →  当前时间</li>
 *    <li>updateTime  →  当前时间</li>
 *    <li>creatorId   →  当前登录用户（从 UserContext 取）</li>
 *    <li>deleted     →  0</li>
 *  </ul>
 */
@Component
public class MyMetaObjectHandler implements MetaObjectHandler {
    /**
     * 插入时需要填充的内容
     * @param metaObject 元对象
     */
    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();
        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
    }

    /**
     * 更新时需要填充的内容
     * @param metaObject 元对象
     */
    @Override
    public void updateFill(MetaObject metaObject) {
        //  更新时因为updateTime已经有值了
        this.setFieldValByName("updateTime", LocalDateTime.now(),metaObject);
    }
}
