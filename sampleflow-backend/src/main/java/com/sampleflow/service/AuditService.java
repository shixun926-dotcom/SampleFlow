package com.sampleflow.service;

import com.sampleflow.entity.OperationLog;
import com.sampleflow.mapper.OperationLogMapper;
import com.sampleflow.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 操作审计服务
 *
 * <p>审计属于旁路能力：写日志失败不应让业务事务回滚。
 * 匿名请求（如小程序首次绑定）没有登录上下文，且 operation_log.user_id
 * 为 NOT NULL + 外键，无法表示「匿名」，因此这类调用必须显式传入操作人
 * {@link #log(Long, String, String, Long, String)}；若误用无参版本，
 * 这里选择跳过写库并告警，而不是抛出 401 中断业务流程。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final OperationLogMapper logMapper;

    /**
     * 以当前登录用户作为操作人。仅适用于已认证请求。
     */
    public void log(String operationType, String bizType, Long bizId, String desc) {
        Long userId = currentUserIdOrNull();
        if (userId == null) {
            log.warn("审计跳过：当前请求无登录上下文 operationType={} bizType={} bizId={}",
                    operationType, bizType, bizId);
            return;
        }
        write(userId, operationType, bizType, bizId, desc);
    }

    /**
     * 显式指定操作人。用于匿名入口（如小程序绑定）在业务成功后记录审计。
     */
    public void log(Long userId, String operationType, String bizType, Long bizId, String desc) {
        if (userId == null) {
            log.warn("审计跳过：未提供操作人 operationType={} bizType={} bizId={}",
                    operationType, bizType, bizId);
            return;
        }
        write(userId, operationType, bizType, bizId, desc);
    }

    private void write(Long userId, String operationType, String bizType, Long bizId, String desc) {
        OperationLog record = new OperationLog();
        record.setUserId(userId);
        record.setOperationType(operationType);
        record.setBizType(bizType);
        record.setBizId(bizId);
        record.setOperationDesc(desc);
        record.setOperationTime(LocalDateTime.now());
        logMapper.insert(record);
    }

    private Long currentUserIdOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof LoginUser loginUser) {
            return loginUser.getUserId();
        }
        return null;
    }
}
