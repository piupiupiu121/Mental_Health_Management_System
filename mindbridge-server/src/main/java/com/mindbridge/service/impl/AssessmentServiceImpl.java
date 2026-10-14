package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mindbridge.entity.AssessmentQuestion;
import com.mindbridge.entity.PsychologicalAssessment;
import com.mindbridge.mapper.AssessmentQuestionMapper;
import com.mindbridge.mapper.PsychologicalAssessmentMapper;
import com.mindbridge.service.AssessmentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 心理测评服务实现
 */
@Slf4j
@Service
public class AssessmentServiceImpl extends ServiceImpl<AssessmentQuestionMapper, AssessmentQuestion>
        implements AssessmentService {

    @Autowired
    private PsychologicalAssessmentMapper assessmentMapper;

    private static final ObjectMapper objectMapper = new ObjectMapper();

    // ===== 量表风险阈值配置 =====
    private static final Map<String, int[][]> RISK_THRESHOLDS = Map.of(
        "PHQ-9", new int[][]{
            {0, 4, 0},
            {5, 9, 1},
            {10, 14, 2},
            {15, 19, 3},
            {20, 27, 4}
        },
        "GAD-7", new int[][]{
            {0, 4, 0},
            {5, 9, 1},
            {10, 14, 2},
            {15, 21, 3}
        }
    );

    // ===== 解读文本 =====
    private static final Map<String, String[]> INTERPRETATIONS = Map.of(
        "PHQ-9", new String[]{
            "当前无明显抑郁症状，继续保持良好的心态。",
            "存在轻度抑郁症状，建议关注自己的情绪变化，适当放松和运动。",
            "存在中度抑郁症状，建议寻求心理咨询或专业帮助。",
            "存在中重度抑郁症状，建议尽快寻求专业医生的帮助。",
            "存在重度抑郁症状，强烈建议立即寻求专业医疗帮助。"
        },
        "GAD-7", new String[]{
            "当前无明显焦虑症状，请继续保持。",
            "存在轻度焦虑症状，建议进行放松训练和正念练习。",
            "存在中度焦虑症状，建议寻求专业的心理辅导。",
            "存在重度焦虑症状，强烈建议尽快寻求专业医生帮助。"
        }
    );

    private static final String[] RISK_LEVELS = {
        "normal", "mild", "moderate", "moderately-severe", "severe"
    };

    @Override
    public List<AssessmentQuestion> getQuestions(String scaleType) {
        LambdaQueryWrapper<AssessmentQuestion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssessmentQuestion::getScaleType, scaleType)
                .eq(AssessmentQuestion::getStatus, 1)
                .orderByAsc(AssessmentQuestion::getQuestionNo);
        return this.list(wrapper);
    }

    @Override
    public PsychologicalAssessment submitAssessment(Long userId, String scaleType,
                                                     List<Map<String, Integer>> answers, int completionTime) {
        int totalScore = answers.stream().mapToInt(m -> m.getOrDefault("score", 0)).sum();

        Map<String, Object> detailMap = new LinkedHashMap<>();
        detailMap.put("answers", answers);
        detailMap.put("totalScore", totalScore);
        String scoreDetail;
        try {
            scoreDetail = objectMapper.writeValueAsString(detailMap);
        } catch (Exception e) {
            log.error("序列化 scoreDetail 失败", e);
            scoreDetail = "{}";
        }

        int level = evaluateRiskLevel(scaleType, totalScore);
        String riskLevel = RISK_LEVELS[level];
        String interpretation = INTERPRETATIONS.getOrDefault(scaleType, new String[0])[level];

        PsychologicalAssessment record = new PsychologicalAssessment();
        record.setUserId(userId);
        record.setScaleType(scaleType);
        record.setTotalScore(totalScore);
        record.setScoreDetail(scoreDetail);
        record.setInterpretation(interpretation);
        record.setRiskLevel(riskLevel);
        record.setCompletionTime(completionTime);
        record.setCreateTime(LocalDateTime.now());
        assessmentMapper.insert(record);

        log.info("心理测评提交成功: userId={}, scaleType={}, totalScore={}, riskLevel={}",
                userId, scaleType, totalScore, riskLevel);
        return record;
    }

    @Override
    public List<PsychologicalAssessment> getHistory(Long userId, String scaleType) {
        LambdaQueryWrapper<PsychologicalAssessment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PsychologicalAssessment::getUserId, userId)
                .eq(PsychologicalAssessment::getScaleType, scaleType)
                .orderByDesc(PsychologicalAssessment::getCreateTime);
        return assessmentMapper.selectList(wrapper);
    }

    @Override
    public PsychologicalAssessment getLatestAssessment(Long userId) {
        LambdaQueryWrapper<PsychologicalAssessment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PsychologicalAssessment::getUserId, userId)
                .orderByDesc(PsychologicalAssessment::getCreateTime)
                .last("LIMIT 1");
        return assessmentMapper.selectOne(wrapper);
    }

    @Override
    public PsychologicalAssessment getAssessmentById(Long id) {
        return assessmentMapper.selectById(id);
    }

    private int evaluateRiskLevel(String scaleType, int totalScore) {
        int[][] thresholds = RISK_THRESHOLDS.get(scaleType);
        if (thresholds == null) return 0;
        for (int[] row : thresholds) {
            if (totalScore >= row[0] && totalScore <= row[1]) {
                return row[2];
            }
        }
        return thresholds[thresholds.length - 1][2];
    }
}
