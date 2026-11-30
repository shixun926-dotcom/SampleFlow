package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 二维码/条形码凭证
 */
@Data
@TableName("qr_credential")
public class QrCredential {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String credentialNo;
    private String credentialToken;
    private String bizType;
    private Long bizId;
    private String codeType;
    private String status;
    private Long issuerId;
    private LocalDateTime issuedAt;
    private LocalDateTime expireAt;
    private Integer maxScanCount;
    private Integer usedScanCount;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    /** 乐观锁版本号（防并发扣减次数） */
    @Version
    private Integer version;
}
