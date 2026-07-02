package com.mindbridge.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.mindbridge.entity.AssessmentQuestion;
import com.mindbridge.entity.PsychologicalAssessment;

import java.util.List;
import java.util.Map;

/**
 * 心理测评服务接口
 */
public interface AssessmentService extends IService<AssessmentQuestion> {

    /** 根据量表类型查询题目列表 */
    List<AssessmentQuestion> getQuestions(String scaleType);

    /** 提交测评并计算得分 */
    PsychologicalAssessment submitAssessment(Long userId, String scaleType, List<Map<String, Integer>> answers, int completionTime);

    /** 查询用户某量表的历史测评记录（按时间倒序） */
    List<PsychologicalAssessment> getHistory(Long userId, String scaleType);

    /** 获取用户最近一次测评记录（不限量表） */
    PsychologicalAssessment getLatestAssessment(Long userId);

    /** 根据ID查询测评记录 */
    PsychologicalAssessment getAssessmentById(Long id);
}
