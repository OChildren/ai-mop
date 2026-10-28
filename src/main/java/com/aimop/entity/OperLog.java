package com.aimop.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;


/**
 * 操作日志实体，对应 t_oper_log 表
 */
@Data
@TableName("t_oper_log")
public class OperLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 id
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 操作人ID
     */
    private Long userId;

    /**
     * 操作人账号
     */
    private String username;

    /**
     * 模块名称
     */
    private String module;

    /**
     * 操作描述
     */
    private String operation;

    /**
     * 方法签名
     */
    private String method;

    /**
     * 入参Json
     */
    private String params;

    /**
     * 返回内容
     */
    private String result;

    /**
     * 客户端IP
     */
    private String ip;

    /**
     * 操作耗时
     */
    private Long costTime;

    /**
     * 操作是否成功
     * 1=成功 0=失败
     */
    private Integer success;

    /**
     * 异常信息
     */
    private String errorMsg;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
