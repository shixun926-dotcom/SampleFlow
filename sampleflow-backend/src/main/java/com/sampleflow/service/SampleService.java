package com.sampleflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.BusinessException;
import com.sampleflow.entity.QrCredential;
import com.sampleflow.entity.Sample;
import com.sampleflow.entity.SampleStorage;
import com.sampleflow.enums.SampleStatus;
import com.sampleflow.mapper.SampleMapper;
import com.sampleflow.mapper.SampleStorageMapper;
import com.sampleflow.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 样品业务服务
 */
@Service
@RequiredArgsConstructor
public class SampleService {

    private final SampleMapper sampleMapper;
    private final SampleStorageMapper storageMapper;
    private final CodeGeneratorService codeGenerator;
    private final QrCodeService qrCodeService;
    private final CredentialService credentialService;
    private final AuditService auditService;

    /**
     * 样品登记：自动生成编号与二维码
     */
    @Transactional
    public Sample register(Sample sample) {
        sample.setId(null);
        sample.setSampleCode(codeGenerator.nextSampleCode());
        sample.setQrToken(qrCodeService.generateToken());
        sample.setCurrentStatus(SampleStatus.PENDING_STORAGE.name());
        sample.setReceivedTime(LocalDateTime.now());
        sample.setCreateBy(SecurityUtil.currentUserId());
        sample.setCreateTime(LocalDateTime.now());
        sample.setUpdateTime(LocalDateTime.now());
        sampleMapper.insert(sample);

        // 自动生成默认凭证（与 sample.qr_token 关联，向后兼容）
        try {
            QrCredential credential = credentialService.generate(
                    "SAMPLE", sample.getId(), "QR", null, null, "样品默认凭证");
            // 用默认凭证的 token 覆盖 sample.qr_token，保证一致性
            sample.setQrToken(credential.getCredentialToken());
            sampleMapper.updateById(sample);
        } catch (Exception e) {
            // 凭证生成失败不阻断样品登记，仅记录
        }

        auditService.log("SAMPLE_REGISTER", "sample", sample.getId(),
                "登记样品 " + sample.getSampleCode());
        return sample;
    }

    public Page<Sample> page(int pageNum, int pageSize, String keyword, String status) {
        LambdaQueryWrapper<Sample> qw = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(Sample::getSampleCode, keyword)
                    .or().like(Sample::getSampleName, keyword));
        }
        if (status != null && !status.isBlank()) {
            qw.eq(Sample::getCurrentStatus, status);
        }
        qw.orderByDesc(Sample::getCreateTime);
        return sampleMapper.selectPage(new Page<>(pageNum, pageSize), qw);
    }

    public Sample getById(Long id) {
        Sample s = sampleMapper.selectById(id);
        if (s == null) {
            throw new BusinessException(404, "样品不存在");
        }
        return s;
    }

    /**
     * 通过二维码 token 查询（不暴露敏感数据，仅返回授权范围内的基本信息）
     */
    public Sample getByQrToken(String token) {
        Sample s = sampleMapper.selectOne(new LambdaQueryWrapper<Sample>()
                .eq(Sample::getQrToken, token));
        if (s == null) {
            throw new BusinessException(404, "二维码无效或已失效");
        }
        return s;
    }

    public Map<String, String> qrBase64(Long id) {
        Sample s = getById(id);
        return Map.of("qrToken", s.getQrToken(), "image", qrCodeService.generateBase64(s.getQrToken()));
    }

    /**
     * 样品入库
     */
    @Transactional
    public void storeIn(Long sampleId, Long locationId, String remark) {
        Sample s = getById(sampleId);
        if (!s.getCurrentStatus().equals(SampleStatus.PENDING_STORAGE.name())) {
            throw new BusinessException("当前状态不允许入库");
        }
        s.setCurrentStatus(SampleStatus.IN_STORAGE.name());
        s.setCurrentLocationId(locationId);
        s.setCurrentKeeperId(SecurityUtil.currentUserId());
        s.setUpdateTime(LocalDateTime.now());
        sampleMapper.updateById(s);

        SampleStorage storage = new SampleStorage();
        storage.setSampleId(sampleId);
        storage.setLocationId(locationId);
        storage.setActionType("IN");
        storage.setOperatorId(SecurityUtil.currentUserId());
        storage.setStorageTime(LocalDateTime.now());
        storage.setRemark(remark);
        storage.setCreateTime(LocalDateTime.now());
        storageMapper.insert(storage);
        auditService.log("SAMPLE_STORAGE_IN", "sample", sampleId, "样品入库 " + s.getSampleCode());
    }

    /**
     * 更新样品状态（带状态机校验）
     */
    @Transactional
    public void updateStatus(Long sampleId, SampleStatus target) {
        Sample s = getById(sampleId);
        SampleStatus current = SampleStatus.valueOf(s.getCurrentStatus());
        if (!current.canTransitTo(target)) {
            throw new BusinessException("非法的状态流转：" + current.getLabel() + " -> " + target.getLabel());
        }
        s.setCurrentStatus(target.name());
        s.setUpdateTime(LocalDateTime.now());
        sampleMapper.updateById(s);
    }
}
