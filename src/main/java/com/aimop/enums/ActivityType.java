package com.aimop.enums;

import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

/**
 * 提供一个活动类型枚举 方便业务通过数据库中的编码 转成文字,以及后期如果新增类型方便管理
 */
@Getter
public enum ActivityType {
    FULL_REDUCE(1, "满减"),
    DISCOUNT(2, "折扣"),
    FREE_GIFT(3, "赠品"),
    LUCKY_DRAW(4, "抽奖");
    //  类型编码
    private final Integer code;
    //  类型对应中文名称
    private final String name;

    ActivityType(Integer code, String name) {
        this.code = code;
        this.name = name;
    }

    /**
     * 设计一个 通过 code 查询 name 的方法
     */
    private static final Map<Integer, ActivityType> ACTIVITY_TYPE_MAP = new HashMap<>();
    static {
        for (ActivityType activityType : ActivityType.values()){
            ACTIVITY_TYPE_MAP.put(activityType.getCode(),activityType);
        }
    }

    /**
     * 根据编码获取中文名称（用于展示）
     * 查不到返回兜底文案，不能抛异常 —— 展示场景下一条脏数据不该让整个页面挂掉
     */
    public static String activityName(Integer code) {
        ActivityType type = ACTIVITY_TYPE_MAP.get(code);
        return type == null ? "未知类型(" + code + ")" : type.getName();
    }

}
