package com.sampleflow.service;

import com.sampleflow.entity.OperationLog;
import com.sampleflow.mapper.OperationLogMapper;
import com.sampleflow.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 操作审计服务
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final OperationLogMapper logMapper;

    public void log(String operationType, String bizType, Long bizId, String desc) {
        OperationLog log = new OperationLog();
        log.setUserId(SecurityUtil.currentUserId());
        log.setOperationType(operationType);
        log.setBizType(bizType);
        log.setBizId(bizId);
        log.setOperationDesc(desc);
        log.setOperationTime(LocalDateTime.now());
        logMapper.insert(log);
    }
}
