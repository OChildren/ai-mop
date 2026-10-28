package com.aimop.service;

import com.aimop.entity.OperLog;

public interface OperLogService {
    /**
     * 保存操作日志
     */
    void save(OperLog log);
}
