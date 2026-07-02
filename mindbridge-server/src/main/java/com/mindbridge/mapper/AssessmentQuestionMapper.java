package com.mindbridge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mindbridge.entity.AssessmentQuestion;
import org.apache.ibatis.annotations.Mapper;

/**
 * 测评题目 Mapper
 */
@Mapper
public interface AssessmentQuestionMapper extends BaseMapper<AssessmentQuestion> {
}
