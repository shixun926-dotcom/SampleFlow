package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("test_report")
public class TestReport {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String reportNo;
    private Long sampleId;
    private String reportPath;
    private LocalDateTime generatedTime;
    private String status;
    private Long createBy;
    private LocalDateTime createTime;
}
