package com.mindbridge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.ConversationMessage;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.ConversationMessageMapper;
import com.mindbridge.util.AESUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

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

    @Spy
    private RiskWordAnalyzer riskWordAnalyzer = new RiskWordAnalyzer();

    @InjectMocks
    private RiskMonitoringService riskMonitoringService;

    @Test
    void shouldCreatePendingAlertForFirstRiskMessage() {
        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());

        riskMonitoringService.evaluateAndRecord(8L, 21L, 101L, "我不想活了，想跳楼。");

        ArgumentCaptor<AlertRecord> captor = ArgumentCaptor.forClass(AlertRecord.class);
        verify(alertRecordMapper).insert(captor.capture());
        AlertRecord inserted = captor.getValue();
        assertThat(inserted.getUserId()).isEqualTo(8L);
        assertThat(inserted.getSessionId()).isEqualTo(21L);
        assertThat(inserted.getMessageId()).isEqualTo(101L);
        assertThat(inserted.getRiskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(inserted.getStatus()).isEqualTo("pending");
    }

    @Test
    void shouldUpgradeExistingUnclosedAlertAndReplaceTriggerMessage() {
        AlertRecord existing = new AlertRecord();
        existing.setId(99L);
        existing.setUserId(8L);
        existing.setSessionId(21L);
        existing.setMessageId(90L);
        existing.setRiskLevel(RiskWordAnalyzer.MEDIUM);
        existing.setStatus("processing");
        existing.setTriggerContent("之前压力很大，很抑郁。");

        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(existing));

        riskMonitoringService.evaluateAndRecord(8L, 21L, 102L, "我现在真的想死。");

        assertThat(existing.getId()).isEqualTo(99L);
        assertThat(existing.getRiskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(existing.getStatus()).isEqualTo("processing");
        assertThat(existing.getMessageId()).isEqualTo(102L);
        assertThat(existing.getTriggerContent()).isEqualTo("我现在真的想死。");
        verify(alertRecordMapper).updateById(existing);
        verify(conversationMessageMapper, org.mockito.Mockito.times(2))
                .updateById(any(ConversationMessage.class));
    }

    @Test
    void shouldPromoteCurrentLowRiskMessageUsingFullHistory() {
        AESUtil aesUtil = new AESUtil();
        aesUtil.setSecretKey("MindBridgeDefaultKey12345678!");

        ConversationMessage previous = new ConversationMessage();
        previous.setId(50L);
        previous.setSessionId(21L);
        previous.setUserId(8L);
        previous.setRole("user");
        previous.setContent(AESUtil.encrypt("我之前真的想死。"));

        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(previous));
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());

        riskMonitoringService.evaluateAndRecord(8L, 21L, 104L, "今天还是有点压力。");

        ArgumentCaptor<AlertRecord> captor = ArgumentCaptor.forClass(AlertRecord.class);
        verify(alertRecordMapper).insert(captor.capture());
        assertThat(captor.getValue().getRiskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(captor.getValue().getTriggerContent()).isEqualTo("今天还是有点压力。");
    }

    @Test
    void shouldIgnoreMessagesWithoutRiskExpression() {
        riskMonitoringService.evaluateAndRecord(8L, 21L, 105L, "今天天气不错。");

        verifyNoInteractions(conversationMessageMapper);
        verifyNoInteractions(alertRecordMapper);
    }

    @Test
    void shouldNotDowngradeExistingHighRiskAlert() {
        AlertRecord existing = new AlertRecord();
        existing.setId(100L);
        existing.setUserId(8L);
        existing.setSessionId(21L);
        existing.setMessageId(91L);
        existing.setRiskLevel(RiskWordAnalyzer.HIGH);
        existing.setStatus("pending");
        existing.setTriggerContent("我之前想死。");

        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(existing));

        riskMonitoringService.evaluateAndRecord(8L, 21L, 103L, "今天只是有点压力。");

        assertThat(existing.getRiskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(existing.getTriggerContent()).isEqualTo("今天只是有点压力。");
        assertThat(existing.getMessageId()).isEqualTo(103L);
        verify(alertRecordMapper).updateById(existing);
    }
}