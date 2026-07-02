package com.mindbridge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mindbridge.entity.PsychologicalAssessment;
import org.apache.ibatis.annotations.Mapper;

/**
 * 心理测评记录 Mapper
 */
@Mapper
public interface PsychologicalAssessmentMapper extends BaseMapper<PsychologicalAssessment> {
}
