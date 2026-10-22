package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.config.StompPrincipal;
import com.mindbridge.entity.AppointmentCommunication;
import com.mindbridge.entity.CounselorAppointment;
import com.mindbridge.mapper.AppointmentCommunicationMapper;
import com.mindbridge.mapper.CounselorAppointmentMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.util.AESUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentCommunicationServiceImplTest {

    @Mock
    private AppointmentCommunicationMapper communicationMapper;

    @Mock
    private CounselorAppointmentMapper appointmentMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private AppointmentCommunicationServiceImpl service;

    @Test
    void shouldOpenConversationWithSystemMessage() {
        CounselorAppointment appointment = appointment("confirmed");
        when(appointmentMapper.selectById(1L)).thenReturn(appointment);
        when(communicationMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);

        service.openConversation(1L);

        ArgumentCaptor<AppointmentCommunication> captor = ArgumentCaptor.forClass(AppointmentCommunication.class);
        verify(communicationMapper).insert(captor.capture());
        AppointmentCommunication inserted = captor.getValue();
        assertThat(inserted.getSenderType()).isEqualTo("system");
        assertThat(AESUtil.decrypt(inserted.getContent())).contains("预约已确认", "2026-10-20");
    }

    @Test
    void shouldRejectOtherVisitor() {
        when(appointmentMapper.selectById(1L)).thenReturn(appointment("confirmed"));

        assertThatThrownBy(() -> service.getDetail(1L, 99L, "user"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("无权");
    }

    @Test
    void shouldRejectSendingBeforeAppointmentConfirmed() {
        when(appointmentMapper.selectById(1L)).thenReturn(appointment("pending"));

        assertThatThrownBy(() -> service.handleWsSend(
                1L, new StompPrincipal(8L, "visitor", "user"), "你好"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("尚未确认");
    }

    private CounselorAppointment appointment(String status) {
        CounselorAppointment appointment = new CounselorAppointment();
        appointment.setId(1L);
        appointment.setUserId(8L);
        appointment.setCounselorId(4L);
        appointment.setTopic("考试焦虑");
        appointment.setAppointmentDate(LocalDate.of(2026, 10, 20));
        appointment.setStartTime(LocalTime.of(14, 0));
        appointment.setEndTime(LocalTime.of(14, 50));
        appointment.setStatus(status);
        return appointment;
    }
}
