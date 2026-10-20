package com.aimop.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("T_USER")
public class User implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 登录账号
     */
    private String username;

    /**
     * 加密后的密码
     * 因为密码不能返回给前端 所以用 @JsonIgnore 注释
     */
    @JsonIgnore
    private String password;

    /**
     * 用户昵称
     */
    private String nickname;

    /**
     * 邮箱
     */
    private String email;

    /**
     * 数据状态 涉及逻辑删除
     * yml里面配置的是 1 为删除 0 为有效
     */
    private Integer status;

    /**
     * 逻辑删除标记
     * <p>yml 里配了 logic-delete-field: deleted
     * 所以这个字段不需要手动处理，deleteById 会自动变成 UPDATE deleted=1
     */
    @TableLogic
    @JsonIgnore
    private Integer deleted;

    /**
     * 创建时间
     * <p>fill = INSERT —— 插入时自动填充
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 数据更新时间
     * <p>fill = INSERT_UPDATE —— 插入和更新时都自动填充
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;


}
