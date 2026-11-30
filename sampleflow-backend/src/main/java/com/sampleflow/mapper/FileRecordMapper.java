package com.sampleflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sampleflow.entity.FileRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FileRecordMapper extends BaseMapper<FileRecord> {
}
