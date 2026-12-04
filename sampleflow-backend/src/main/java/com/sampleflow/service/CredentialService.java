package com.sampleflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.BusinessException;
import com.sampleflow.entity.QrCredential;
import com.sampleflow.entity.QrScanLog;
import com.sampleflow.entity.Sample;
import com.sampleflow.enums.CredentialStatus;
import com.sampleflow.mapper.QrCredentialMapper;
import com.sampleflow.mapper.QrScanLogMapper;
import com.sampleflow.mapper.SampleMapper;
import com.sampleflow.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 二维码/条形码凭证服务：生成、扫描验证、撤销、补发。
 *
 * <p>凭证独立于业务对象，统一承载生成/分发/扫描/失效/撤销全流程。
 * 扫描验证按顺序校验：存在性 → 状态 → 有效期 → 次数 → 防重放 → 扣减。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CredentialService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final QrCredentialMapper credentialMapper;
    private final QrScanLogMapper scanLogMapper;
    private final SampleMapper sampleMapper;
    private final QrCodeService qrCodeService;
    private final AuditService auditService;
    private final ScanRateLimiter scanRateLimiter;

    @Value("${sampleflow.scan.default-expire-days:30}")
    private int defaultExpireDays;

    @Value("${sampleflow.scan.default-max-scan-count:100}")
    private int defaultMaxScanCount;

    /**
     * 生成凭证
     */
    @Transactional
    public QrCredential generate(String bizType, Long bizId, String codeType,
                                 LocalDateTime expireAt, Integer maxScanCount, String remark) {
        QrCredential credential = new QrCredential();
        credential.setBizType(bizType);
        credential.setBizId(bizId);
        credential.setCodeType(codeType == null ? "QR" : codeType);
        credential.setStatus(CredentialStatus.ACTIVE.name());
        credential.setIssuerId(SecurityUtil.currentUserId());
        credential.setIssuedAt(LocalDateTime.now());
        credential.setExpireAt(expireAt != null ? expireAt : LocalDateTime.now().plusDays(defaultExpireDays));
        credential.setMaxScanCount(maxScanCount != null ? maxScanCount : defaultMaxScanCount);
        credential.setUsedScanCount(0);
        credential.setRemark(remark);
        credential.setVersion(0);
        credential.setCreateTime(LocalDateTime.now());
        credential.setUpdateTime(LocalDateTime.now());

        // 凭证号/token 唯一键碰撞时重新生成，最多重试 5 次
        boolean inserted = false;
        for (int attempt = 0; attempt < 5 && !inserted; attempt++) {
            credential.setCredentialNo(generateNo());
            credential.setCredentialToken(generateToken());
            try {
                credentialMapper.insert(credential);
                inserted = true;
            } catch (DuplicateKeyException e) {
                if (attempt == 4) {
                    throw new BusinessException("凭证生成失败，请重试");
                }
            }
        }

        auditService.log("CREDENTIAL_GENERATE", "credential", credential.getId(),
                "生成凭证 " + credential.getCredentialNo() + "（" + bizType + "#" + bizId + "）");
        return credential;
    }

    /**
     * 生成凭证码图（二维码或条形码），返回 Base64 图片
     */
    public String codeImage(QrCredential credential) {
        if ("BARCODE".equalsIgnoreCase(credential.getCodeType())) {
            return qrCodeService.generateBarcodeBase64(credential.getCredentialToken());
        }
        return qrCodeService.generateBase64(credential.getCredentialToken());
    }

    /**
     * 扫描验证：返回校验结果 + 按角色裁剪的绑定对象信息
     */
    @Transactional
    public Map<String, Object> scan(String token, String nonce, String clientIp, String userAgent) {
        if (!scanRateLimiter.allow(clientIp == null ? "unknown" : clientIp)) {
            return result("RATE_LIMITED", "扫码过于频繁，请稍后再试");
        }

        QrCredential credential = credentialMapper.selectOne(new LambdaQueryWrapper<QrCredential>()
                .eq(QrCredential::getCredentialToken, token));

        // 1. 凭证不存在：可能是误扫了样品身份码，回查一次并给出可操作提示
        if (credential == null) {
            recordLog(null, token, null, "INVALID", clientIp, userAgent, nonce);
            Sample sample = sampleMapper.selectOne(new LambdaQueryWrapper<Sample>()
                    .eq(Sample::getQrToken, token));
            if (sample != null) {
                return result("SAMPLE_CODE", "这是样品身份码（" + sample.getSampleCode()
                        + "），请使用「凭证管理」生成并下发的凭证码核验");
            }
            return result("INVALID", "凭证无效");
        }

        // 2. 状态校验
        CredentialStatus status = CredentialStatus.valueOf(credential.getStatus());
        if (status != CredentialStatus.ACTIVE) {
            recordLog(credential.getId(), token, null, status.name(), clientIp, userAgent, nonce);
            return result(status.name(), "凭证" + status.getLabel());
        }

        // 3. 有效期校验
        if (credential.getExpireAt() != null && credential.getExpireAt().isBefore(LocalDateTime.now())) {
            credential.setStatus(CredentialStatus.EXPIRED.name());
            credentialMapper.updateById(credential);
            recordLog(credential.getId(), token, null, "EXPIRED", clientIp, userAgent, nonce);
            return result("EXPIRED", "凭证已过期");
        }

        // 4. 次数校验
        if (credential.getMaxScanCount() != null
                && credential.getUsedScanCount() >= credential.getMaxScanCount()) {
            credential.setStatus(CredentialStatus.EXHAUSTED.name());
            credentialMapper.updateById(credential);
            recordLog(credential.getId(), token, null, "EXHAUSTED", clientIp, userAgent, nonce);
            return result("EXHAUSTED", "凭证扫描次数已用尽");
        }

        // 5. nonce 原子占位：唯一键冲突即拒绝，避免「先查再插」竞态
        Long scannerId = tryGetCurrentUserId();
        QrScanLog reserved = reserveLog(credential.getId(), token, scannerId, clientIp, userAgent, nonce);
        if (reserved == null) {
            return result("DENIED", "重复的扫描请求");
        }

        // 6. 匿名只读预览，不扣减扫描次数
        if (scannerId == null) {
            finishLog(reserved, "SUCCESS");
            return result("SUCCESS", "验证通过", successData(credential, null));
        }

        // 7. 登录用户扣减次数（乐观锁）
        if (!tryDeduct(credential)) {
            finishLog(reserved, "DENIED");
            return result("DENIED", "操作过于频繁，请重试");
        }

        finishLog(reserved, "SUCCESS");
        return result("SUCCESS", "验证通过", successData(credential, scannerId));
    }

    /**
     * 撤销凭证（人工作废，不可逆）
     */
    @Transactional
    public void revoke(Long credentialId) {
        QrCredential credential = getById(credentialId);
        if (credential.getStatus().equals(CredentialStatus.REVOKED.name())) {
            throw new BusinessException("凭证已撤销");
        }
        credential.setStatus(CredentialStatus.REVOKED.name());
        credential.setUpdateTime(LocalDateTime.now());
        credentialMapper.updateById(credential);
        auditService.log("CREDENTIAL_REVOKE", "credential", credentialId,
                "撤销凭证 " + credential.getCredentialNo());
    }

    /**
     * 补发：旧凭证失效（若仍有效则撤销），生成全新 token 的新凭证
     */
    @Transactional
    public QrCredential reissue(Long credentialId, String remark) {
        QrCredential old = getById(credentialId);
        // 旧凭证仍有效时才需撤销；已撤销/过期/用尽的直接补发新凭证
        if (CredentialStatus.ACTIVE.name().equals(old.getStatus())) {
            old.setStatus(CredentialStatus.REVOKED.name());
            old.setUpdateTime(LocalDateTime.now());
            credentialMapper.updateById(old);
            auditService.log("CREDENTIAL_REVOKE", "credential", credentialId,
                    "补发前置撤销旧凭证 " + old.getCredentialNo());
        }
        QrCredential fresh = generate(old.getBizType(), old.getBizId(), old.getCodeType(),
                old.getExpireAt(), old.getMaxScanCount(),
                remark == null ? "补发（原凭证 " + old.getCredentialNo() + "）" : remark);
        return fresh;
    }

    public QrCredential getById(Long id) {
        QrCredential c = credentialMapper.selectById(id);
        if (c == null) {
            throw new BusinessException(404, "凭证不存在");
        }
        return c;
    }

    public QrCredential getByToken(String token) {
        return credentialMapper.selectOne(new LambdaQueryWrapper<QrCredential>()
                .eq(QrCredential::getCredentialToken, token));
    }

    public Page<QrCredential> page(int pageNum, int pageSize, String bizType, Long bizId, String status) {
        LambdaQueryWrapper<QrCredential> qw = new LambdaQueryWrapper<>();
        if (bizType != null && !bizType.isBlank()) {
            qw.eq(QrCredential::getBizType, bizType);
        }
        if (bizId != null) {
            qw.eq(QrCredential::getBizId, bizId);
        }
        if (status != null && !status.isBlank()) {
            qw.eq(QrCredential::getStatus, status);
        }
        qw.orderByDesc(QrCredential::getCreateTime);
        return credentialMapper.selectPage(new Page<>(pageNum, pageSize), qw);
    }

    public Page<QrScanLog> scanLogPage(int pageNum, int pageSize, Long credentialId) {
        LambdaQueryWrapper<QrScanLog> qw = new LambdaQueryWrapper<>();
        if (credentialId != null) {
            qw.eq(QrScanLog::getCredentialId, credentialId);
        }
        qw.orderByDesc(QrScanLog::getScanTime);
        return scanLogMapper.selectPage(new Page<>(pageNum, pageSize), qw);
    }

    // ---------- 私有辅助 ----------

    /**
     * 扫描成功的返回字段：匿名请求仅返回对象类型；凭证编号与业务对象 ID 需登录后可见。
     */
    private Map<String, Object> successData(QrCredential credential, Long scannerId) {
        Map<String, Object> data = new HashMap<>();
        data.put("result", "SUCCESS");
        data.put("bizType", credential.getBizType());
        if (scannerId != null) {
            data.put("credentialNo", credential.getCredentialNo());
            data.put("bizId", credential.getBizId());
        }
        return data;
    }

    private boolean tryDeduct(QrCredential credential) {
        // 乐观锁 CAS：used_scan_count + 1，靠 @Version 的 version 字段自动 CAS
        credential.setUsedScanCount(credential.getUsedScanCount() + 1);
        credential.setUpdateTime(LocalDateTime.now());
        int rows = credentialMapper.updateById(credential);
        return rows > 0;
    }

    /**
     * 原子占位审计：利用 nonce 唯一约束防止并发重放；冲突或落库失败返回 null。
     */
    private QrScanLog reserveLog(Long credentialId, String token, Long scannerId,
                                 String clientIp, String userAgent, String nonce) {
        try {
            QrScanLog logEntry = new QrScanLog();
            logEntry.setCredentialId(credentialId);
            logEntry.setCredentialToken(token);
            logEntry.setScannerId(scannerId);
            logEntry.setScanTime(LocalDateTime.now());
            logEntry.setScanResult("PENDING");
            logEntry.setClientIp(clientIp);
            logEntry.setUserAgent(userAgent);
            logEntry.setNonce(nonce);
            scanLogMapper.insert(logEntry);
            return logEntry;
        } catch (DuplicateKeyException e) {
            return null;
        } catch (Exception e) {
            log.warn("扫描审计占位失败：{}", e.getMessage());
            return null;
        }
    }

    private void finishLog(QrScanLog logEntry, String result) {
        if (logEntry == null || logEntry.getId() == null) {
            return;
        }
        try {
            logEntry.setScanResult(result);
            scanLogMapper.updateById(logEntry);
        } catch (Exception e) {
            log.warn("扫描审计结果更新失败：{}", e.getMessage());
        }
    }

    private void recordLog(Long credentialId, String token, Long scannerId,
                           String result, String clientIp, String userAgent, String nonce) {
        try {
            QrScanLog logEntry = new QrScanLog();
            logEntry.setCredentialId(credentialId);
            logEntry.setCredentialToken(token);
            logEntry.setScannerId(scannerId);
            logEntry.setScanTime(LocalDateTime.now());
            logEntry.setScanResult(result);
            logEntry.setClientIp(clientIp);
            logEntry.setUserAgent(userAgent);
            logEntry.setNonce(nonce);
            scanLogMapper.insert(logEntry);
        } catch (Exception e) {
            // 审计落库失败不影响主流程，仅记录日志
            log.warn("扫描审计记录失败：{}", e.getMessage());
        }
    }

    private Long tryGetCurrentUserId() {
        try {
            return SecurityUtil.currentUserId();
        } catch (Exception e) {
            return null; // 匿名
        }
    }

    private String generateNo() {
        return "QC" + LocalDateTime.now().format(NO_FMT)
                + String.format("%06d", (int) (Math.random() * 1000000));
    }

    private String generateToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private Map<String, Object> result(String code, String message) {
        return result(code, message, null);
    }

    private Map<String, Object> result(String code, String message, Map<String, Object> data) {
        Map<String, Object> m = new HashMap<>();
        m.put("code", code);
        m.put("message", message);
        if (data != null) {
            m.putAll(data);
        }
        return m;
    }
}
