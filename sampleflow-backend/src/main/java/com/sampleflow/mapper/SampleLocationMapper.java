package com.sampleflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sampleflow.entity.SampleLocation;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SampleLocationMapper extends BaseMapper<SampleLocation> {
}
