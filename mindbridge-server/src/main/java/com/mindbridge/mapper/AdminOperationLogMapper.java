package com.mindbridge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mindbridge.entity.AdminOperationLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AdminOperationLogMapper extends BaseMapper<AdminOperationLog> {
}