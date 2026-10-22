package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.mindbridge.config.StompPrincipal;
import com.mindbridge.entity.AppointmentCommunication;
import com.mindbridge.entity.CounselorAppointment;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AppointmentCommunicationMapper;
import com.mindbridge.mapper.CounselorAppointmentMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.AppointmentCommunicationService;
import com.mindbridge.util.AESUtil;
import com.mindbridge.vo.AppointmentCommunicationDetailVO;
import com.mindbridge.vo.AppointmentCommunicationMessageVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 预约沟通消息存储、权限校验与 STOMP 推送。 */
@Slf4j
@Service
public class AppointmentCommunicationServiceImpl implements AppointmentCommunicationService {

    private static final Set<String> READABLE_STATUSES = Set.of("confirmed", "completed", "cancelled");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    @Autowired
    private AppointmentCommunicationMapper communicationMapper;

    @Autowired
    private CounselorAppointmentMapper appointmentMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void openConversation(Long appointmentId) {
        CounselorAppointment appointment = requireAppointment(appointmentId);
        if (!READABLE_STATUSES.contains(appointment.getStatus())) {
            return;
        }
        long count = communicationMapper.selectCount(new LambdaQueryWrapper<AppointmentCommunication>()
                .eq(AppointmentCommunication::getAppointmentId, appointmentId));
        if (count > 0) {
            return;
        }
        String content = "预约已确认，可以开始沟通。\n预约时间："
                + appointment.getAppointmentDate().format(DATE_FORMAT) + " "
                + appointment.getStartTime().format(TIME_FORMAT) + " - "
                + appointment.getEndTime().format(TIME_FORMAT);
        AppointmentCommunication message = buildMessage(appointment, "system", content.trim());
        communicationMapper.insert(message);
        runAfterCommit(() -> pushToParticipants(appointment, message));
    }

    @Override
    public AppointmentCommunicationDetailVO getDetail(Long appointmentId, Long userId, String role) {
        CounselorAppointment appointment = requireAccess(appointmentId, userId, role);
        List<AppointmentCommunication> messages = communicationMapper.selectList(
                new LambdaQueryWrapper<AppointmentCommunication>()
                        .eq(AppointmentCommunication::getAppointmentId, appointmentId)
                        .orderByAsc(AppointmentCommunication::getCreateTime)
                        .orderByAsc(AppointmentCommunication::getId));

        AppointmentCommunicationDetailVO vo = new AppointmentCommunicationDetailVO();
        vo.setAppointmentId(appointmentId);
        vo.setMyRole(role);
        vo.setStatus(appointment.getStatus());
        vo.setTopic(appointment.getTopic());
        vo.setAppointmentDate(appointment.getAppointmentDate());
        vo.setStartTime(appointment.getStartTime());
        vo.setEndTime(appointment.getEndTime());
        vo.setPeerName("user".equals(role)
                ? displayName(userMapper.selectById(appointment.getCounselorId()), "疏导师")
                : displayName(userMapper.selectById(appointment.getUserId()), "来访者"));
        vo.setMessages(messages.stream().map(message -> toVO(message, role)).collect(Collectors.toList()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int markRead(Long appointmentId, Long userId, String role) {
        requireAccess(appointmentId, userId, role);
        return communicationMapper.update(null, new LambdaUpdateWrapper<AppointmentCommunication>()
                .eq(AppointmentCommunication::getAppointmentId, appointmentId)
                .ne(AppointmentCommunication::getSenderType, role)
                .eq(AppointmentCommunication::getIsRead, 0)
                .set(AppointmentCommunication::getIsRead, 1)
                .set(AppointmentCommunication::getReadAt, LocalDateTime.now()));
    }

    @Override
    public int countUnread(Long userId, String role) {
        if (userId == null || (!"user".equals(role) && !"counselor".equals(role))) {
            return 0;
        }
        LambdaQueryWrapper<CounselorAppointment> appointmentWrapper = new LambdaQueryWrapper<CounselorAppointment>()
                .in(CounselorAppointment::getStatus, READABLE_STATUSES);
        if ("user".equals(role)) {
            appointmentWrapper.eq(CounselorAppointment::getUserId, userId);
        } else {
            appointmentWrapper.eq(CounselorAppointment::getCounselorId, userId);
        }
        List<Long> appointmentIds = appointmentMapper.selectList(appointmentWrapper).stream()
                .map(CounselorAppointment::getId).toList();
        if (appointmentIds.isEmpty()) {
            return 0;
        }
        return Math.toIntExact(communicationMapper.selectCount(new LambdaQueryWrapper<AppointmentCommunication>()
                .in(AppointmentCommunication::getAppointmentId, appointmentIds)
                .ne(AppointmentCommunication::getSenderType, role)
                .eq(AppointmentCommunication::getIsRead, 0)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AppointmentCommunicationMessageVO handleWsSend(Long appointmentId, StompPrincipal principal, String content) {
        if (principal == null || !StringUtils.hasText(principal.getRole())) {
            throw new IllegalArgumentException("未登录，无法发送消息");
        }
        String role = principal.getRole();
        if (!"user".equals(role) && !"counselor".equals(role)) {
            throw new IllegalArgumentException("当前角色不支持预约沟通");
        }
        CounselorAppointment appointment = requireAccess(appointmentId, principal.getUserId(), role);
        if (!"confirmed".equals(appointment.getStatus())) {
            throw new IllegalArgumentException("当前预约状态不可发送消息");
        }
        if (!StringUtils.hasText(content)) {
            throw new IllegalArgumentException("消息内容不能为空");
        }
        String trimmed = content.trim();
        if (trimmed.length() > 2000) {
            throw new IllegalArgumentException("消息内容不能超过2000字");
        }
        AppointmentCommunication message = buildMessage(appointment, role, trimmed);
        communicationMapper.insert(message);
        pushToParticipants(appointment, message);
        return toVO(message, role);
    }

    private AppointmentCommunication buildMessage(CounselorAppointment appointment, String senderType, String content) {
        LocalDateTime now = LocalDateTime.now();
        AppointmentCommunication message = new AppointmentCommunication();
        message.setAppointmentId(appointment.getId());
        message.setUserId(appointment.getUserId());
        message.setCounselorId(appointment.getCounselorId());
        message.setSenderType(senderType);
        message.setContent(AESUtil.encrypt(content));
        message.setIsRead(0);
        message.setCreateTime(now);
        message.setUpdateTime(now);
        return message;
    }

    private CounselorAppointment requireAccess(Long appointmentId, Long userId, String role) {
        CounselorAppointment appointment = requireAppointment(appointmentId);
        if ("user".equals(role) && !Objects.equals(appointment.getUserId(), userId)) {
            throw new IllegalArgumentException("无权访问该预约沟通");
        }
        if ("counselor".equals(role) && !Objects.equals(appointment.getCounselorId(), userId)) {
            throw new IllegalArgumentException("无权访问该预约沟通");
        }
        if (!READABLE_STATUSES.contains(appointment.getStatus())) {
            throw new IllegalArgumentException("预约尚未确认，暂时无法沟通");
        }
        return appointment;
    }

    private CounselorAppointment requireAppointment(Long appointmentId) {
        CounselorAppointment appointment = appointmentId == null ? null : appointmentMapper.selectById(appointmentId);
        if (appointment == null) {
            throw new IllegalArgumentException("预约记录不存在");
        }
        return appointment;
    }

    private void pushToParticipants(CounselorAppointment appointment, AppointmentCommunication message) {
        String destination = "/queue/appointment-comm/" + appointment.getId();
        try {
            messagingTemplate.convertAndSendToUser(String.valueOf(appointment.getUserId()), destination,
                    toVO(message, "user"));
        } catch (Exception e) {
            log.warn("推送预约消息到来访者失败: appointmentId={}, userId={}", appointment.getId(), appointment.getUserId(), e);
        }
        try {
            messagingTemplate.convertAndSendToUser(String.valueOf(appointment.getCounselorId()), destination,
                    toVO(message, "counselor"));
        } catch (Exception e) {
            log.warn("推送预约消息到疏导师失败: appointmentId={}, counselorId={}",
                    appointment.getId(), appointment.getCounselorId(), e);
        }
    }

    private AppointmentCommunicationMessageVO toVO(AppointmentCommunication message, String role) {
        AppointmentCommunicationMessageVO vo = new AppointmentCommunicationMessageVO();
        vo.setId(message.getId());
        vo.setAppointmentId(message.getAppointmentId());
        vo.setSenderType(message.getSenderType());
        vo.setContent(AESUtil.decrypt(message.getContent()));
        vo.setMine(!"system".equals(message.getSenderType()) && role.equals(message.getSenderType()));
        vo.setIsRead(message.getIsRead());
        vo.setCreateTime(message.getCreateTime());
        return vo;
    }

    private String displayName(User user, String fallback) {
        if (user == null) {
            return fallback;
        }
        return StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getUsername();
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
