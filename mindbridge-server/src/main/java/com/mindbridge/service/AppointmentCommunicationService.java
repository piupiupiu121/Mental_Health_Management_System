package com.mindbridge.service;

import com.mindbridge.config.StompPrincipal;
import com.mindbridge.vo.AppointmentCommunicationDetailVO;
import com.mindbridge.vo.AppointmentCommunicationMessageVO;

/** 预约确认后的医患在线沟通。 */
public interface AppointmentCommunicationService {

    /** 确认预约后幂等开通会话并写入系统消息。 */
    void openConversation(Long appointmentId);

    AppointmentCommunicationDetailVO getDetail(Long appointmentId, Long userId, String role);

    int markRead(Long appointmentId, Long userId, String role);

    int countUnread(Long userId, String role);

    AppointmentCommunicationMessageVO handleWsSend(Long appointmentId, StompPrincipal principal, String content);
}
