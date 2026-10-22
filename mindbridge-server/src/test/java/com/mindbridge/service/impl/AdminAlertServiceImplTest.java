package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertQualityFeedback;
import com.mindbridge.entity.RiskIntentAssessment;
import com.mindbridge.mapper.AlertQualityFeedbackMapper;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.RiskIntentAssessmentMapper;
import com.mindbridge.vo.AlertQualityStatsVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAlertServiceImplTest {

    @Mock
    private AlertRecordMapper alertRecordMapper;

    @Mock
    private AlertQualityFeedbackMapper alertQualityFeedbackMapper;

    @Mock
    private RiskIntentAssessmentMapper riskIntentAssessmentMapper;

    @InjectMocks
    private AdminAlertServiceImpl adminAlertService;

    @Test
    void shouldAggregateQualityFeedbackAndCorrections() {
        when(alertRecordMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(10L);
        when(alertQualityFeedbackMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(
                feedback("confirmed", "SUICIDAL_PLAN", "high"),
                feedback("false_positive", "HELP_SEEKING", "none"),
                feedback("confirmed", "HELP_SEEKING", "low"),
                feedback("false_positive", null, null)
        ));
        when(riskIntentAssessmentMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(
                assessment("alert", "ignore"),
                assessment("alert", "alert"),
                assessment("watch", "ignore")
        ));

        AlertQualityStatsVO stats = adminAlertService.qualityStats(30);

        assertThat(stats.getTotalAlerts()).isEqualTo(10L);
        assertThat(stats.getTotalFeedback()).isEqualTo(4L);
        assertThat(stats.getConfirmed()).isEqualTo(2L);
        assertThat(stats.getFalsePositive()).isEqualTo(2L);
        assertThat(stats.getFeedbackCoverage()).isEqualTo(40.0);
        assertThat(stats.getConfirmedRate()).isEqualTo(50.0);
        assertThat(stats.getFalsePositiveRate()).isEqualTo(50.0);
        assertThat(stats.getCorrectedIntentCount()).isEqualTo(3L);
        assertThat(stats.getCorrectedRiskLevelCount()).isEqualTo(3L);
        assertThat(stats.getShadowAssessmentCount()).isEqualTo(3L);
        assertThat(stats.getShadowAlertSuggestedCount()).isEqualTo(2L);
        assertThat(stats.getShadowAlertRate()).isEqualTo(66.7);
        assertThat(stats.getShadowOnlySuggestedCount()).isEqualTo(1L);
        assertThat(stats.getCorrectedIntentDistribution())
                .anySatisfy(item -> {
                    assertThat(item.getKey()).isEqualTo("HELP_SEEKING");
                    assertThat(item.getCount()).isEqualTo(2L);
                });
    }

    @Test
    void shouldBuildShadowEvaluationPageAndCorrectionMatches() {
        RiskIntentAssessment first = shadowAssessment(
                1L, 1L, "alert", "ignore", "SUICIDAL_PLAN", "high", "deepseek-v4-flash", "risk-intent-v1");
        RiskIntentAssessment second = shadowAssessment(
                2L, 2L, "alert", "alert", "HELP_SEEKING", "medium", "deepseek-v4-flash", "risk-intent-v1");
        RiskIntentAssessment third = shadowAssessment(
                3L, null, "watch", "ignore", "HELP_SEEKING", "low", "deepseek-v4-flash", "risk-intent-v1");
        when(riskIntentAssessmentMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(first, second, third));
        AlertQualityFeedback firstFeedback = feedback("confirmed", "SUICIDAL_PLAN", "high");
        firstFeedback.setAlertId(1L);
        AlertQualityFeedback secondFeedback = feedback("false_positive", "SUICIDAL_IDEATION", "medium");
        secondFeedback.setAlertId(2L);
        when(alertQualityFeedbackMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(firstFeedback, secondFeedback));

        var evaluation = adminAlertService.shadowEvaluation(30, null, null, null, 1, 20);

        assertThat(evaluation.getTotalAssessments()).isEqualTo(3L);
        assertThat(evaluation.getShadowAlertSuggested()).isEqualTo(2L);
        assertThat(evaluation.getShadowOnlySuggested()).isEqualTo(1L);
        assertThat(evaluation.getCorrectedSamples()).isEqualTo(2L);
        assertThat(evaluation.getIntentMatchedCount()).isEqualTo(1L);
        assertThat(evaluation.getRiskLevelMatchedCount()).isEqualTo(2L);
        assertThat(evaluation.getPage().getRecords()).hasSize(3);
        assertThat(evaluation.getModelBreakdown()).hasSize(1);
        assertThat(evaluation.getIntentBreakdown()).isNotEmpty();
    }

    private RiskIntentAssessment assessment(String shadowDecision, String decision) {
        RiskIntentAssessment assessment = new RiskIntentAssessment();
        assessment.setShadowMode(true);
        assessment.setShadowDecision(shadowDecision);
        assessment.setDecision(decision);
        assessment.setCreateTime(java.time.LocalDateTime.now());
        return assessment;
    }

    private RiskIntentAssessment shadowAssessment(Long id, Long alertId, String shadowDecision,
                                                   String decision, String shadowIntent,
                                                   String shadowLevel, String model, String promptVersion) {
        RiskIntentAssessment assessment = assessment(shadowDecision, decision);
        assessment.setId(id);
        assessment.setAlertId(alertId);
        assessment.setShadowRiskIntent(shadowIntent);
        assessment.setShadowRiskLevel(shadowLevel);
        assessment.setModelName(model);
        assessment.setPromptVersion(promptVersion);
        assessment.setUserId(8L);
        return assessment;
    }

    private AlertQualityFeedback feedback(String type, String intent, String level) {
        AlertQualityFeedback feedback = new AlertQualityFeedback();
        feedback.setFeedbackType(type);
        feedback.setCorrectedIntent(intent);
        feedback.setCorrectedRiskLevel(level);
        feedback.setCreateTime(java.time.LocalDateTime.now());
        return feedback;
    }
}
