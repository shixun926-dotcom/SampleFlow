package com.sampleflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sampleflow.entity.TestTask;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TestTaskMapper extends BaseMapper<TestTask> {
}
