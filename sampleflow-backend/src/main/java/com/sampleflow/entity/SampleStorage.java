package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sample_storage")
public class SampleStorage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sampleId;
    private Long locationId;
    private String actionType;
    private Long operatorId;
    private LocalDateTime storageTime;
    private String remark;
    private LocalDateTime createTime;
}
