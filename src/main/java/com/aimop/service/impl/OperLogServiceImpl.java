package com.aimop.service.impl;

import com.aimop.entity.OperLog;
import com.aimop.mapper.OperLogMapper;
import com.aimop.service.OperLogService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class OperLogServiceImpl implements OperLogService {

    @Resource
    OperLogMapper operLogMapper;

    /**
     * 为什么要单独开一个service 因为写在其他service里面的话 会被回滚掉
     * @param log
     */
    @Override
    //  加入事务
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void save(OperLog log) {
        operLogMapper.insert(log);
    }
}
