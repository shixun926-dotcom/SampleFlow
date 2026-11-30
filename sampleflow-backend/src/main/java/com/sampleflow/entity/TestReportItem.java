package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("test_report_item")
public class TestReportItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reportId;
    private Long taskId;
}
