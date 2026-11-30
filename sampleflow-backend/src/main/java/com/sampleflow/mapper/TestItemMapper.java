package com.sampleflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sampleflow.entity.TestItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TestItemMapper extends BaseMapper<TestItem> {
}
