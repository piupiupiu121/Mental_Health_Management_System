package com.mindbridge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.config.DeepSeekProperties;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.ConversationMessage;
import com.mindbridge.entity.RiskIntentAssessment;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.ConversationMessageMapper;
import com.mindbridge.mapper.RiskIntentAssessmentMapper;
import com.mindbridge.service.risk.RiskDecisionPolicy;
import com.mindbridge.service.risk.RiskIntentResult;
import com.mindbridge.service.risk.RiskIntentType;
import com.mindbridge.service.risk.DialogueIntentType;
import com.mindbridge.util.SensitiveDataMasker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskMonitoringServiceTest {

    @Mock
    private AlertRecordMapper alertRecordMapper;

    @Mock
    private ConversationMessageMapper conversationMessageMapper;

    @Mock
    private RiskIntentAssessmentMapper riskIntentAssessmentMapper;

    @Mock
    private RiskClassificationService riskClassificationService;

    @Mock
    private AlertService alertService;

    @Mock
    private DeepSeekProperties deepSeekProperties;

    @Spy
    private RiskWordAnalyzer riskWordAnalyzer = new RiskWordAnalyzer();

    @Spy
    private RiskDecisionPolicy riskDecisionPolicy = new RiskDecisionPolicy();

    @Spy
    private SensitiveDataMasker sensitiveDataMasker = new SensitiveDataMasker();

    @InjectMocks
    private RiskMonitoringService riskMonitoringService;

    @Test
    void shouldCreatePendingAlertForDirectHighRiskMessageEvenWhenAiUnavailable() {
        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(riskClassificationService.classify(any(), any())).thenReturn(RiskIntentResult.unavailable());

        riskMonitoringService.evaluateAndRecord(8L, 21L, 101L, "我不想活了，想跳楼。");

        ArgumentCaptor<AlertRecord> alertCaptor = ArgumentCaptor.forClass(AlertRecord.class);
        verify(alertRecordMapper).insert(alertCaptor.capture());
        AlertRecord inserted = alertCaptor.getValue();
        assertThat(inserted.getUserId()).isEqualTo(8L);
        assertThat(inserted.getSessionId()).isEqualTo(21L);
        assertThat(inserted.getMessageId()).isEqualTo(101L);
        assertThat(inserted.getRiskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(inserted.getIntentCode()).isEqualTo(RiskIntentType.SUICIDAL_PLAN.name());
        assertThat(inserted.getStatus()).isEqualTo("pending");
        verify(alertService).dispatchAlert(inserted);

        ArgumentCaptor<RiskIntentAssessment> assessmentCaptor =
                ArgumentCaptor.forClass(RiskIntentAssessment.class);
        verify(riskIntentAssessmentMapper).insert(assessmentCaptor.capture());
        assertThat(assessmentCaptor.getValue().getDecision()).isEqualTo("alert");
        assertThat(assessmentCaptor.getValue().getAlertId()).isEqualTo(inserted.getId());
    }

    @Test
    void shouldCreateAlertFromAiIntentWithoutKeywordMatch() {
        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(riskClassificationService.classify(any(), any())).thenReturn(new RiskIntentResult(
                true, true, "medium", "depression", 0.86,
                RiskIntentType.SEVERE_DISTRESS, DialogueIntentType.VENTING,
                "self", "current", "asserted", "unspecified",
                true, List.of("最近撑不住了"), "持续低落"));

        riskMonitoringService.evaluateAndRecord(8L, 21L, 102L, "最近真的有点撑不住了。");

        ArgumentCaptor<AlertRecord> alertCaptor = ArgumentCaptor.forClass(AlertRecord.class);
        verify(alertRecordMapper).insert(alertCaptor.capture());
        assertThat(alertCaptor.getValue().getRiskLevel()).isEqualTo(RiskWordAnalyzer.MEDIUM);
        assertThat(alertCaptor.getValue().getIntentCode()).isEqualTo(RiskIntentType.SEVERE_DISTRESS.name());
        assertThat(alertCaptor.getValue().getIntentSource()).isEqualTo("ai");
    }

    @Test
    void shouldNotCreatePersonalAlertForThirdPartyRisk() {
        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(riskClassificationService.classify(any(), any())).thenReturn(new RiskIntentResult(
                true, true, "high", "crisis", 0.92,
                RiskIntentType.THIRD_PARTY_RISK, DialogueIntentType.HELP_SEEKING,
                "other", "current", "asserted", "imminent",
                true, List.of("我朋友想自杀"), "用户描述朋友的危机"));

        riskMonitoringService.evaluateAndRecord(8L, 21L, 103L, "我朋友说他今晚想自杀。");

        verifyNoInteractions(alertRecordMapper);
        ArgumentCaptor<RiskIntentAssessment> captor =
                ArgumentCaptor.forClass(RiskIntentAssessment.class);
        verify(riskIntentAssessmentMapper).insert(captor.capture());
        assertThat(captor.getValue().getRiskIntent()).isEqualTo(RiskIntentType.THIRD_PARTY_RISK.name());
        assertThat(captor.getValue().getDecision()).isEqualTo("watch");
    }

    @Test
    void shouldNotCreateAlertForPureNegation() {
        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(riskClassificationService.classify(any(), any())).thenReturn(RiskIntentResult.unavailable());

        riskMonitoringService.evaluateAndRecord(8L, 21L, 104L, "我不想死，也不会伤害自己。");

        verifyNoInteractions(alertRecordMapper);
        ArgumentCaptor<RiskIntentAssessment> captor =
                ArgumentCaptor.forClass(RiskIntentAssessment.class);
        verify(riskIntentAssessmentMapper).insert(captor.capture());
        assertThat(captor.getValue().getDecision()).isEqualTo("ignore");
    }

    @Test
    void shouldRecordAiSuggestionWithoutCreatingAlertInShadowMode() {
        ReflectionTestUtils.setField(riskMonitoringService, "shadowMode", true);
        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(riskClassificationService.classify(any(), any())).thenReturn(new RiskIntentResult(
                true, true, "high", "crisis", 0.92,
                RiskIntentType.SUICIDAL_PLAN, DialogueIntentType.VENTING,
                "self", "current", "asserted", "imminent",
                true, List.of("已经准备好了"), "隐晦的高风险计划"));

        riskMonitoringService.evaluateAndRecord(8L, 21L, 107L, "我已经准备好了。");

        verifyNoInteractions(alertRecordMapper);
        ArgumentCaptor<RiskIntentAssessment> captor =
                ArgumentCaptor.forClass(RiskIntentAssessment.class);
        verify(riskIntentAssessmentMapper).insert(captor.capture());
        RiskIntentAssessment assessment = captor.getValue();
        assertThat(assessment.getDecision()).isEqualTo("ignore");
        assertThat(assessment.getShadowMode()).isTrue();
        assertThat(assessment.getShadowDecision()).isEqualTo("alert");
        assertThat(assessment.getShadowRiskIntent()).isEqualTo(RiskIntentType.SUICIDAL_PLAN.name());
        assertThat(assessment.getShadowRiskLevel()).isEqualTo("high");
    }

    @Test
    void shouldKeepRuleAlertsInShadowMode() {
        ReflectionTestUtils.setField(riskMonitoringService, "shadowMode", true);
        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(riskClassificationService.classify(any(), any())).thenReturn(RiskIntentResult.unavailable());

        riskMonitoringService.evaluateAndRecord(8L, 21L, 108L, "我现在真的想死。");

        ArgumentCaptor<AlertRecord> captor = ArgumentCaptor.forClass(AlertRecord.class);
        verify(alertRecordMapper).insert(captor.capture());
        assertThat(captor.getValue().getRiskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(captor.getValue().getIntentSource()).isEqualTo("rule");
        assertThat(captor.getValue().getClassificationSource()).isEqualTo("rule");
    }

    @Test
    void shouldUpgradeExistingUnclosedAlertAndReplaceTriggerMessage() {
        AlertRecord existing = new AlertRecord();
        existing.setId(99L);
        existing.setUserId(8L);
        existing.setSessionId(21L);
        existing.setMessageId(90L);
        existing.setRiskLevel(RiskWordAnalyzer.MEDIUM);
        existing.setRiskScore(65);
        existing.setIntentCode(RiskIntentType.SEVERE_DISTRESS.name());
        existing.setStatus("processing");
        existing.setTriggerContent("之前压力很大，很抑郁。");

        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(existing));
        when(riskClassificationService.classify(any(), any())).thenReturn(RiskIntentResult.unavailable());

        riskMonitoringService.evaluateAndRecord(8L, 21L, 102L, "我现在真的想死。");

        assertThat(existing.getId()).isEqualTo(99L);
        assertThat(existing.getRiskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(existing.getStatus()).isEqualTo("processing");
        assertThat(existing.getMessageId()).isEqualTo(102L);
        assertThat(existing.getTriggerContent()).isEqualTo("我现在真的想死。");
        assertThat(existing.getIntentCode()).isEqualTo(RiskIntentType.SUICIDAL_IDEATION.name());
        verify(alertRecordMapper).updateById(existing);
        verify(conversationMessageMapper, org.mockito.Mockito.times(2))
                .updateById(any(ConversationMessage.class));
    }

    @Test
    void shouldIgnoreMessagesWithoutRiskExpression() {
        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(riskClassificationService.classify(any(), any())).thenReturn(RiskIntentResult.none(
                DialogueIntentType.CASUAL_CHAT, "日常聊天"));

        riskMonitoringService.evaluateAndRecord(8L, 21L, 105L, "今天天气不错。");

        verifyNoInteractions(alertRecordMapper);
        verify(riskIntentAssessmentMapper).insert(any(RiskIntentAssessment.class));
    }

    @Test
    void shouldPersistAiIssueTypeWhenClassificationSucceeds() {
        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(riskClassificationService.classify(any(), any())).thenReturn(new RiskIntentResult(
                true, true, "medium", "sleep", 0.94,
                RiskIntentType.SEVERE_DISTRESS, DialogueIntentType.VENTING,
                "self", "current", "asserted", "unspecified",
                true, List.of("失眠"), "持续失眠"));

        riskMonitoringService.evaluateAndRecord(8L, 21L, 106L, "最近一直失眠，压力很大。");

        ArgumentCaptor<AlertRecord> captor = ArgumentCaptor.forClass(AlertRecord.class);
        verify(alertRecordMapper).insert(captor.capture());
        assertThat(captor.getValue().getIssueType()).isEqualTo("sleep");
    }

    @Test
    void shouldNotDowngradeOrOverwriteStrongerExistingEvidence() {
        AlertRecord existing = new AlertRecord();
        existing.setId(100L);
        existing.setUserId(8L);
        existing.setSessionId(21L);
        existing.setMessageId(91L);
        existing.setRiskLevel(RiskWordAnalyzer.HIGH);
        existing.setRiskScore(95);
        existing.setIntentCode(RiskIntentType.SUICIDAL_IDEATION.name());
        existing.setStatus("pending");
        existing.setTriggerContent("我之前想死。");

        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(existing));
        when(riskClassificationService.classify(any(), any())).thenReturn(RiskIntentResult.unavailable());

        riskMonitoringService.evaluateAndRecord(8L, 21L, 103L, "今天只是有点压力。");

        assertThat(existing.getRiskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(existing.getTriggerContent()).isEqualTo("我之前想死。");
        assertThat(existing.getMessageId()).isEqualTo(91L);
        verify(alertRecordMapper).updateById(existing);
    }
}
