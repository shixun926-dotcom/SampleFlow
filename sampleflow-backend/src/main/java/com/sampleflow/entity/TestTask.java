package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("test_task")
public class TestTask {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String taskCode;
    private Long sampleId;
    private Long testItemId;
    private Long assignedUserId;
    private String taskStatus;
    private String priority;
    private LocalDateTime planFinishTime;
    private LocalDateTime actualFinishTime;
    private Long createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    /** 乐观锁版本号 */
    @Version
    private Integer version;
}
