package com.mindbridge.service.impl;

import com.mindbridge.config.StompPrincipal;
import com.mindbridge.dto.AppointmentCallSignalRequest;
import com.mindbridge.entity.CounselorAppointment;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.CounselorAppointmentMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.vo.AppointmentCallSignalVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentCallServiceImplTest {

    @Mock
    private CounselorAppointmentMapper appointmentMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private AppointmentCallServiceImpl service;

    @Test
    void shouldRelaySignalToOtherAppointmentParticipant() {
        when(appointmentMapper.selectById(1L)).thenReturn(appointment("voice"));
        User visitor = new User();
        visitor.setUserId(8L);
        visitor.setNickname("来访者");
        when(userMapper.selectById(8L)).thenReturn(visitor);

        service.relay(new StompPrincipal(8L, "visitor", "user"), signal("invite"));

        ArgumentCaptor<AppointmentCallSignalVO> captor = ArgumentCaptor.forClass(AppointmentCallSignalVO.class);
        verify(messagingTemplate).convertAndSendToUser(eq("4"), eq("/queue/appointment-call"), captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo("invite");
        assertThat(captor.getValue().getFromName()).isEqualTo("来访者");
        assertThat(captor.getValue().getConsultationType()).isEqualTo("voice");
    }

    @Test
    void shouldRejectNonParticipant() {
        when(appointmentMapper.selectById(1L)).thenReturn(appointment("video"));

        assertThatThrownBy(() -> service.relay(
                new StompPrincipal(99L, "other", "user"), signal("invite")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("无权");
    }

    @Test
    void shouldRejectCallForTextAppointment() {
        when(appointmentMapper.selectById(1L)).thenReturn(appointment("text"));

        assertThatThrownBy(() -> service.relay(
                new StompPrincipal(8L, "visitor", "user"), signal("invite")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("不是语音或视频");
    }

    private AppointmentCallSignalRequest signal(String type) {
        AppointmentCallSignalRequest signal = new AppointmentCallSignalRequest();
        signal.setAppointmentId(1L);
        signal.setType(type);
        signal.setPayload(Map.of("sdp", "test"));
        return signal;
    }

    private CounselorAppointment appointment(String type) {
        CounselorAppointment appointment = new CounselorAppointment();
        appointment.setId(1L);
        appointment.setUserId(8L);
        appointment.setCounselorId(4L);
        appointment.setStatus("confirmed");
        appointment.setConsultationType(type);
        appointment.setTopic("沟通测试");
        return appointment;
    }
}
