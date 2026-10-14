package com.aimop.common.result;


import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 结果分页包装类
 */
@Data
public class PageResult<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 当前页业务数据集
     */
    private List<T> records;

    /**
     * 总记录数
     */
    private long total;

    /**
     * 页码 当前页 从 1 开始
     */
    private long pageNum;

    /**
     * 每页条数
     */
    private long pageSize;


    /**
     * 无参构造器
     */
    public PageResult() {
    }

    /**
     * 全参构造器
     */
    public PageResult(List<T> records, long total, long pageNum, long pageSize) {
        this.records = records == null ? Collections.emptyList() : records;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
        this.total = total;
    }

    /**
     *  空结果
     */
    public static <T> PageResult<T> empty(long pageNum, long pageSize) {
        return new PageResult<>(Collections.emptyList(), 0, pageNum, pageSize);
    }

    /**
     *  用于计算总页数
     */
    public long getTotalPages(){
        return total == 0 ? 0 : (total + pageSize - 1) / pageSize;
    }
}
