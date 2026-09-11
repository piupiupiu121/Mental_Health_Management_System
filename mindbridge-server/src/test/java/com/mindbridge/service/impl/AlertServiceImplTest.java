package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.ConversationMessage;
import com.mindbridge.entity.ConversationSession;
import com.mindbridge.exception.ForbiddenException;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.ConversationMessageMapper;
import com.mindbridge.mapper.ConversationSessionMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.util.AESUtil;
import com.mindbridge.util.SensitiveDataMasker;
import com.mindbridge.vo.AlertSessionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
}