package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sample_transfer")
public class SampleTransfer {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sampleId;
    private Long fromUserId;
    private Long toUserId;
    private LocalDateTime transferTime;
    private LocalDateTime receiveTime;
    private String transferStatus;
    private String remark;
    private LocalDateTime createTime;
}
