package com.sampleflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.BusinessException;
import com.sampleflow.entity.Sample;
import com.sampleflow.entity.SampleTransfer;
import com.sampleflow.enums.TransferStatus;
import com.sampleflow.mapper.SampleMapper;
import com.sampleflow.mapper.SampleTransferMapper;
import com.sampleflow.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 样品流转（交接）服务
 */
@Service
@RequiredArgsConstructor
public class TransferService {

    private final SampleTransferMapper transferMapper;
    private final SampleMapper sampleMapper;
    private final AuditService auditService;

    /**
     * 发起交接
     */
    @Transactional
    public SampleTransfer create(Long sampleId, Long toUserId, String remark) {
        Sample sample = sampleMapper.selectById(sampleId);
        if (sample == null) {
            throw new BusinessException(404, "样品不存在");
        }
        Long fromUserId = sample.getCurrentKeeperId();
        if (fromUserId == null) {
            throw new BusinessException("样品当前无保管人，无法交接");
        }
        SampleTransfer transfer = new SampleTransfer();
        transfer.setSampleId(sampleId);
        transfer.setFromUserId(fromUserId);
        transfer.setToUserId(toUserId);
        transfer.setTransferTime(LocalDateTime.now());
        transfer.setTransferStatus(TransferStatus.PENDING.name());
        transfer.setRemark(remark);
        transfer.setCreateTime(LocalDateTime.now());
        transferMapper.insert(transfer);
        auditService.log("SAMPLE_TRANSFER_CREATE", "sample", sampleId,
                "发起交接 " + sample.getSampleCode());
        return transfer;
    }

    /**
     * 确认接收
     */
    @Transactional
    public void confirm(Long transferId) {
        SampleTransfer t = transferMapper.selectById(transferId);
        if (t == null) {
            throw new BusinessException(404, "交接记录不存在");
        }
        if (!TransferStatus.PENDING.name().equals(t.getTransferStatus())) {
            throw new BusinessException("该交接记录已处理");
        }
        // 只有接收人能确认
        if (!SecurityUtil.currentUserId().equals(t.getToUserId())) {
            throw new BusinessException(403, "仅接收人可确认接收");
        }
        t.setTransferStatus(TransferStatus.RECEIVED.name());
        t.setReceiveTime(LocalDateTime.now());
        transferMapper.updateById(t);

        // 更新样品保管人
        Sample sample = sampleMapper.selectById(t.getSampleId());
        sample.setCurrentKeeperId(t.getToUserId());
        sample.setUpdateTime(LocalDateTime.now());
        sampleMapper.updateById(sample);
        auditService.log("SAMPLE_TRANSFER_CONFIRM", "sample", t.getSampleId(), "确认接收样品");
    }

    public Page<SampleTransfer> pageBySample(Long sampleId, int pageNum, int pageSize) {
        return transferMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<SampleTransfer>()
                        .eq(SampleTransfer::getSampleId, sampleId)
                        .orderByDesc(SampleTransfer::getCreateTime));
    }
}
