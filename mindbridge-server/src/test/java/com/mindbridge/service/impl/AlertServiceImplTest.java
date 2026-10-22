package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertQualityFeedback;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.AlertTransferLog;
import com.mindbridge.entity.ConversationMessage;
import com.mindbridge.entity.ConversationSession;
import com.mindbridge.entity.User;
import com.mindbridge.dto.AlertQualityFeedbackRequest;
import com.mindbridge.dto.CounselorTransferRequest;
import com.mindbridge.exception.ForbiddenException;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.AlertQualityFeedbackMapper;
import com.mindbridge.mapper.AlertTransferLogMapper;
import com.mindbridge.mapper.ConversationMessageMapper;
import com.mindbridge.mapper.ConversationSessionMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.CounselorAlertPushService;
import com.mindbridge.service.CommunicationService;
import com.mindbridge.util.AESUtil;
import com.mindbridge.util.SensitiveDataMasker;
import com.mindbridge.vo.AlertSessionVO;
import com.mindbridge.vo.AlertVO;
import org.junit.jupiter.api.BeforeEach;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertServiceImplTest {

    @Mock
    private AlertRecordMapper alertRecordMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private ConversationSessionMapper conversationSessionMapper;

    @Mock
    private ConversationMessageMapper conversationMessageMapper;

    @Mock
    private CounselorAlertPushService counselorAlertPushService;

    @Mock
    private AlertQualityFeedbackMapper alertQualityFeedbackMapper;

    @Mock
    private AlertTransferLogMapper alertTransferLogMapper;

    @Mock
    private CommunicationService communicationService;

    @Spy
    private SensitiveDataMasker sensitiveDataMasker = new SensitiveDataMasker();

    @InjectMocks
    private AlertServiceImpl alertService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(alertService, "baseMapper", alertRecordMapper);
    }

    @Test
    void shouldRejectCounselorWhoHasNotClaimedAlert() {
        AlertRecord record = baseRecord();
        record.setStatus("pending");
        record.setAssignedCounselorId(null);
        when(alertRecordMapper.selectById(9006L)).thenReturn(record);

        assertThatThrownBy(() -> alertService.getSessionDetail(9006L, 5L, "counselor"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("尚未接警");
    }

    @Test
    void shouldAllowAssignedCounselorAndMaskSessionContent() {
        AESUtil aesUtil = new AESUtil();
        aesUtil.setSecretKey("MindBridgeDefaultKey12345678!");

        AlertRecord record = baseRecord();
        record.setMessageId(10L);
        record.setTriggerContent("我的手机号13812345678，我想死。");
        record.setJudgeBasis("手机号13812345678");
        when(alertRecordMapper.selectById(9006L)).thenReturn(record);

        ConversationSession session = new ConversationSession();
        session.setId(47L);
        session.setSessionTitle("邮箱zhang@example.com");
        when(conversationSessionMapper.selectById(47L)).thenReturn(session);

        ConversationMessage triggerMessage = new ConversationMessage();
        triggerMessage.setId(10L);
        triggerMessage.setSessionId(47L);
        triggerMessage.setRole("user");
        triggerMessage.setContent(AESUtil.encrypt("我叫张三，手机号13812345678，我想死。"));
        triggerMessage.setIsAlertTrigger(true);
        when(conversationMessageMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(triggerMessage), List.of());

        AlertSessionVO detail = alertService.getSessionDetail(9006L, 4L, "counselor");

        assertThat(detail.getTriggerContent()).isEqualTo("我的手机号138****5678，我想死。");
        assertThat(detail.getSessionTitle()).isEqualTo("邮箱z***@***");
        assertThat(detail.getMessages()).hasSize(1);
        assertThat(detail.getMessages().get(0).getContent())
                .contains("我叫[已脱敏]", "138****5678", "想死")
                .doesNotContain("张三", "13812345678");
    }

    @Test
    void shouldAllowAdminToViewUnclaimedAlert() {
        AlertRecord record = baseRecord();
        record.setStatus("pending");
        record.setAssignedCounselorId(null);
        record.setSessionId(null);
        when(alertRecordMapper.selectById(9006L)).thenReturn(record);

        AlertSessionVO detail = alertService.getSessionDetail(9006L, 2L, "admin");

        assertThat(detail.getAlertId()).isEqualTo(9006L);
        assertThat(detail.getMessages()).isEmpty();
    }

    @Test
    void shouldRejectClaimWhenAlertIsReservedForAnotherCounselor() {
        AlertRecord record = baseRecord();
        record.setStatus("pending");
        record.setAssignedCounselorId(4L);
        when(userMapper.selectById(5L)).thenReturn(counselor(5L));
        when(alertRecordMapper.selectById(9006L)).thenReturn(record);

        assertThatThrownBy(() -> alertService.claimAlert(9006L, 5L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("定向分配给其他疏导师");
    }

    @Test
    void shouldClaimPublicPoolAlertAtomically() {
        AlertRecord pending = baseRecord();
        pending.setStatus("pending");
        pending.setAssignedCounselorId(null);
        AlertRecord claimed = baseRecord();
        claimed.setStatus("processing");
        claimed.setAssignedCounselorId(4L);
        when(userMapper.selectById(4L)).thenReturn(counselor(4L));
        when(alertRecordMapper.claimAlertIfAvailable(9006L, 4L)).thenReturn(1);
        when(alertRecordMapper.selectById(9006L)).thenReturn(claimed);

        AlertVO result = alertService.claimAlert(9006L, 4L);

        assertThat(result.getStatus()).isEqualTo("processing");
        assertThat(result.getCounselorName()).isEqualTo("疏导师4");
    }

    @Test
    void shouldAssignMatchedCounselorAndPushToTarget() {
        AlertRecord alert = new AlertRecord();
        alert.setId(9010L);
        alert.setUserId(1L);
        alert.setIssueType("anxiety");
        when(userMapper.selectBestMatchedCounselorId(eq("anxiety"), anyInt(), any())).thenReturn(4L);
        when(alertRecordMapper.assignCounselorIfUnassigned(9010L, 4L)).thenReturn(1);

        alertService.dispatchAlert(alert);

        assertThat(alert.getAssignedCounselorId()).isEqualTo(4L);
        assertThat(alert.getAssignedAt()).isNotNull();
        verify(counselorAlertPushService).pushToCounselor(4L, alert);
    }

    @Test
    void shouldPushToPublicPoolWhenNoSpecialtyMatches() {
        AlertRecord alert = new AlertRecord();
        alert.setId(9011L);
        alert.setUserId(1L);
        alert.setIssueType("sleep");
        when(userMapper.selectBestMatchedCounselorId(eq("sleep"), anyInt(), any())).thenReturn(null);

        alertService.dispatchAlert(alert);

        verify(counselorAlertPushService).pushToPublicPool(alert);
    }

    @Test
    void shouldTransferProcessingAlertToAnotherCounselor() {
        AlertRecord alert = baseRecord();
        alert.setStatus("processing");
        alert.setAssignedCounselorId(4L);
        when(alertRecordMapper.selectById(9006L)).thenReturn(alert);
        when(userMapper.selectById(5L)).thenReturn(counselor(5L));
        when(alertRecordMapper.transferAssignmentIfOwned(9006L, 4L, 5L)).thenReturn(1);
        CounselorTransferRequest request = new CounselorTransferRequest();
        request.setTargetCounselorId(5L);
        request.setReason("更适合由关系方向疏导师跟进");

        alertService.transferAlert(9006L, 4L, request);

        assertThat(alert.getAssignedCounselorId()).isEqualTo(5L);
        assertThat(alert.getStatus()).isEqualTo("processing");
        verify(alertTransferLogMapper).insert(any(AlertTransferLog.class));
        verify(communicationService).pushSystemMessage(eq(9006L), org.mockito.ArgumentMatchers.contains("转介"));
        verify(counselorAlertPushService).pushToCounselor(5L, alert);
    }

    @Test
    void shouldPersistCorrectedIntentAndRiskLevelInQualityFeedback() {
        AlertRecord alert = baseRecord();
        when(alertRecordMapper.selectById(9006L)).thenReturn(alert);
        when(alertQualityFeedbackMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        AlertQualityFeedbackRequest request = new AlertQualityFeedbackRequest();
        request.setFeedbackType("false_positive");
        request.setCorrectedIntent("HELP_SEEKING");
        request.setCorrectedRiskLevel("none");
        request.setReason("用户在询问求助渠道，没有表达自身危险");

        alertService.submitQualityFeedback(9006L, 4L, request);

        ArgumentCaptor<AlertQualityFeedback> captor =
                ArgumentCaptor.forClass(AlertQualityFeedback.class);
        verify(alertQualityFeedbackMapper).insert(captor.capture());
        assertThat(captor.getValue().getCorrectedIntent()).isEqualTo("HELP_SEEKING");
        assertThat(captor.getValue().getCorrectedRiskLevel()).isEqualTo("none");
        assertThat(captor.getValue().getReason()).contains("求助渠道");
    }

    @Test
    void shouldRejectInvalidCorrectedIntent() {
        AlertRecord alert = baseRecord();
        when(alertRecordMapper.selectById(9006L)).thenReturn(alert);
        AlertQualityFeedbackRequest request = new AlertQualityFeedbackRequest();
        request.setFeedbackType("false_positive");
        request.setCorrectedIntent("UNSUPPORTED_INTENT");
        request.setCorrectedRiskLevel("none");

        assertThatThrownBy(() -> alertService.submitQualityFeedback(9006L, 4L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("修正风险意图");
    }

    private AlertRecord baseRecord() {
        AlertRecord record = new AlertRecord();
        record.setId(9006L);
        record.setUserId(1L);
        record.setSessionId(47L);
        record.setRiskLevel("high");
        record.setStatus("processing");
        record.setAssignedCounselorId(4L);
        record.setRiskKeywords("想死");
        return record;
    }

    private User counselor(Long id) {
        User user = new User();
        user.setUserId(id);
        user.setUsername("counselor" + id);
        user.setNickname("疏导师" + id);
        user.setRole("counselor");
        user.setStatus(1);
        return user;
    }
}
