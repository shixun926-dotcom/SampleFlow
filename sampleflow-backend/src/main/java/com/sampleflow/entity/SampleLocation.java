package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sample_location")
public class SampleLocation {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String locationCode;
    private String locationName;
    private Integer status;
    private LocalDateTime createTime;
}
