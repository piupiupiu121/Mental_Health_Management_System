package com.mindbridge.service.impl;

import com.mindbridge.dto.FeedbackSubmitRequest;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.CaseFeedback;
import com.mindbridge.exception.ForbiddenException;
import com.mindbridge.mapper.*;
import com.mindbridge.vo.FeedbackDetailVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaseFeedbackServiceImplTest {

    @Mock private CaseFeedbackMapper feedbackMapper;
    @Mock private CaseFeedbackHistoryMapper historyMapper;
    @Mock private CaseFeedbackMessageMapper messageMapper;
    @Mock private CaseFeedbackAttachmentMapper attachmentMapper;
    @Mock private CaseFeedbackNotificationMapper notificationMapper;
    @Mock private AlertTransferLogMapper transferLogMapper;
    @Mock private AlertRecordMapper alertRecordMapper;
    @Mock private UserMapper userMapper;

    @InjectMocks
    private CaseFeedbackServiceImpl service;

    @Test
    void shouldRejectFeedbackBeforeCaseIsClaimed() {
        AlertRecord alert = new AlertRecord();
        alert.setId(9006L);
        alert.setUserId(1L);
        alert.setStatus("pending");
        alert.setAssignedCounselorId(null);
        when(alertRecordMapper.selectById(9006L)).thenReturn(alert);

        assertThatThrownBy(() -> service.submitFeedback(9006L, 1L, validRequest(), List.of()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("尚未接警");
    }

    @Test
    void shouldRejectCounselorWhoIsNotAssigned() {
        CaseFeedback feedback = feedback();
        AlertRecord alert = alert();
        when(feedbackMapper.selectById(1L)).thenReturn(feedback);
        when(alertRecordMapper.selectById(9006L)).thenReturn(alert);

        assertThatThrownBy(() -> service.getFeedbackDetail(1L, 5L, "counselor"))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void shouldShowUserCodeToAdminAndAnonymousLabelToCounselor() {
        CaseFeedback feedback = feedback();
        AlertRecord alert = alert();
        when(feedbackMapper.selectById(1L)).thenReturn(feedback);
        when(alertRecordMapper.selectById(9006L)).thenReturn(alert);
        when(historyMapper.selectList(any())).thenReturn(List.of());
        when(messageMapper.selectList(any())).thenReturn(List.of());
        when(attachmentMapper.selectList(any())).thenReturn(List.of());
        when(userMapper.selectById(4L)).thenReturn(null);

        FeedbackDetailVO adminDetail = service.getFeedbackDetail(1L, 2L, "admin");
        FeedbackDetailVO counselorDetail = service.getFeedbackDetail(1L, 4L, "counselor");

        assertThat(adminDetail.getUserCode()).isEqualTo("U000001");
        assertThat(counselorDetail.getUserCode()).isNull();
        assertThat(counselorDetail.getAnonymousUserLabel()).isEqualTo("匿名来访者");
    }

    @Test
    void shouldLockFeedbackThirtyDaysAfterCaseClosed() {
        CaseFeedback feedback = feedback();
        AlertRecord alert = alert();
        alert.setStatus("closed");
        alert.setClosedAt(LocalDateTime.now().minusDays(31));
        when(alertRecordMapper.selectById(9006L)).thenReturn(alert);
        when(feedbackMapper.selectOne(any())).thenReturn(feedback);
        when(historyMapper.selectList(any())).thenReturn(List.of());
        when(messageMapper.selectList(any())).thenReturn(List.of());
        when(attachmentMapper.selectList(any())).thenReturn(List.of());
        when(userMapper.selectById(4L)).thenReturn(null);

        FeedbackDetailVO detail = service.getUserCaseDetail(9006L, 1L);

        assertThat(detail.getLocked()).isTrue();
        assertThat(detail.getEditable()).isFalse();
    }

    private FeedbackSubmitRequest validRequest() {
        FeedbackSubmitRequest request = new FeedbackSubmitRequest();
        request.setOverallScore(5);
        request.setResponseSpeedScore(5);
        request.setProfessionalismScore(5);
        request.setCommunicationScore(5);
        request.setHelpfulnessScore(5);
        return request;
    }

    private CaseFeedback feedback() {
        CaseFeedback feedback = new CaseFeedback();
        feedback.setId(1L);
        feedback.setAlertId(9006L);
        feedback.setUserId(1L);
        feedback.setCounselorId(4L);
        feedback.setStatus("pending");
        feedback.setVersion(1);
        feedback.setOverallScore(5);
        feedback.setResponseSpeedScore(5);
        feedback.setProfessionalismScore(5);
        feedback.setCommunicationScore(5);
        feedback.setHelpfulnessScore(5);
        return feedback;
    }

    private AlertRecord alert() {
        AlertRecord alert = new AlertRecord();
        alert.setId(9006L);
        alert.setUserId(1L);
        alert.setStatus("processing");
        alert.setAssignedCounselorId(4L);
        return alert;
    }
}