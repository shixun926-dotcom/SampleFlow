package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sample")
public class Sample {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String sampleCode;
    private String sampleName;
    private Long categoryId;
    private String sourceUnit;
    private String sampleDescription;
    private LocalDateTime receivedTime;
    private String currentStatus;
    private Long currentLocationId;
    private Long currentKeeperId;
    private String qrToken;
    private Long createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    /** 乐观锁版本号 */
    @Version
    private Integer version;
}
