package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 凭证扫描审计日志
 */
@Data
@TableName("qr_scan_log")
public class QrScanLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long credentialId;
    private String credentialToken;
    private Long scannerId;
    private LocalDateTime scanTime;
    private String scanResult;
    private String clientIp;
    private String userAgent;
    private String nonce;
}
