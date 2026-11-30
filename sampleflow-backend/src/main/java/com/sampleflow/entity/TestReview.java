package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("test_review")
public class TestReview {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long resultId;
    private Long reviewerId;
    private String reviewStatus;
    private String reviewComment;
    private LocalDateTime reviewTime;
}
