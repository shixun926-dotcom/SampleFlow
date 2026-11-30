package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("test_result")
public class TestResult {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private String testValue;
    private String testUnit;
    private String testMethod;
    private String testRemark;
    private Long testerId;
    private LocalDateTime testTime;
    private Integer version;
    private LocalDateTime createTime;
}
