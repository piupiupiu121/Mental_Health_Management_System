package com.mindbridge.service.impl;

import com.mindbridge.config.StompPrincipal;
import com.mindbridge.dto.AppointmentCallSignalRequest;
import com.mindbridge.entity.CounselorAppointment;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.CounselorAppointmentMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.AppointmentCallService;
import com.mindbridge.vo.AppointmentCallSignalVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** 校验预约参与人并转发 WebRTC 信令。 */
@Slf4j
@Service
public class AppointmentCallServiceImpl implements AppointmentCallService {

    private static final Set<String> SIGNAL_TYPES = Set.of(
            "invite", "accept", "offer", "answer", "ice", "reject", "busy", "end");
    private static final String DESTINATION = "/queue/appointment-call";

    @Autowired
    private CounselorAppointmentMapper appointmentMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Override
    public void relay(StompPrincipal principal, AppointmentCallSignalRequest request) {
        if (principal == null || request == null) {
            throw new IllegalArgumentException("通话信令无效");
        }
        String type = request.getType() == null ? "" : request.getType().trim();
        if (!SIGNAL_TYPES.contains(type)) {
            throw new IllegalArgumentException("不支持的通话信令类型");
        }
        CounselorAppointment appointment = appointmentMapper.selectById(request.getAppointmentId());
        if (appointment == null) {
            throw new IllegalArgumentException("预约记录不存在");
        }
        if (!"confirmed".equals(appointment.getStatus())) {
            throw new IllegalArgumentException("当前预约状态不可通话");
        }

        String role = principal.getRole();
        Long peerId;
        if ("user".equals(role) && Objects.equals(appointment.getUserId(), principal.getUserId())) {
            peerId = appointment.getCounselorId();
        } else if ("counselor".equals(role)
                && Objects.equals(appointment.getCounselorId(), principal.getUserId())) {
            peerId = appointment.getUserId();
        } else {
            throw new IllegalArgumentException("无权发起该预约通话");
        }
        if (!"voice".equals(appointment.getConsultationType())
                && !"video".equals(appointment.getConsultationType())) {
            throw new IllegalArgumentException("该预约不是语音或视频咨询");
        }

        User sender = userMapper.selectById(principal.getUserId());
        AppointmentCallSignalVO signal = new AppointmentCallSignalVO();
        signal.setAppointmentId(appointment.getId());
        signal.setType(type);
        signal.setFromUserId(principal.getUserId());
        signal.setFromRole(role);
        signal.setFromName(displayName(sender, "user".equals(role) ? "来访者" : "疏导师"));
        signal.setConsultationType(appointment.getConsultationType());
        signal.setTopic(appointment.getTopic());
        signal.setPayload(request.getPayload() == null ? Map.of() : request.getPayload());
        messagingTemplate.convertAndSendToUser(String.valueOf(peerId), DESTINATION, signal);
        log.debug("[预约通话] appointmentId={}, type={}, from={}, to={}",
                appointment.getId(), type, principal.getUserId(), peerId);
    }

    private String displayName(User user, String fallback) {
        if (user == null) {
            return fallback;
        }
        return StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getUsername();
    }
}
