package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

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

    /** 提交结果时传入的附件 ID（非数据库字段） */
    @TableField(exist = false)
    private List<Long> attachmentIds;

    /** 查询结果中携带的附件信息（非数据库字段） */
    @TableField(exist = false)
    private List<FileRecord> attachments;
}
