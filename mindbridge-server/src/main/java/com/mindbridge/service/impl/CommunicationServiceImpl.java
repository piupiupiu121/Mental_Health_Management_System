package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.mindbridge.config.StompPrincipal;
import com.mindbridge.entity.AlertCommunication;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AlertCommunicationMapper;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.CommunicationService;
import com.mindbridge.util.AESUtil;
import com.mindbridge.vo.CommunicationDetailVO;
import com.mindbridge.vo.CommunicationMessageVO;
import com.mindbridge.vo.CommunicationThreadVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 在线沟通服务实现
 * 消息内容 AES 加密存储，读取时解密；通过 STOMP 用户私有目的地实时推送给双方
 */
@Slf4j
@Service
public class CommunicationServiceImpl implements CommunicationService {

    @Autowired
    private AlertRecordMapper alertRecordMapper;

    @Autowired
    private AlertCommunicationMapper communicationMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Override
    public CommunicationDetailVO getDetail(Long alertId, Long userId, String role) {
        AlertRecord alert = requireAccess(alertId, userId, role);

        CommunicationDetailVO vo = new CommunicationDetailVO();
        vo.setAlertId(alertId);
        vo.setMyRole("user".equals(role) ? "user" : "counselor");

        if ("user".equals(role)) {
            User counselor = alert.getAssignedCounselorId() == null ? null
                    : userMapper.selectById(alert.getAssignedCounselorId());
            vo.setPeerName(displayName(counselor));
        } else {
            vo.setPeerName(maskUserCode(alert.getUserId()));
        }

        LambdaQueryWrapper<AlertCommunication> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AlertCommunication::getAlertId, alertId)
                .orderByAsc(AlertCommunication::getCreateTime)
                .orderByAsc(AlertCommunication::getId);
        List<AlertCommunication> messages = communicationMapper.selectList(wrapper);
        String myRole = vo.getMyRole();
        vo.setMessages(messages.stream()
                .map(m -> toVO(m, myRole))
                .collect(Collectors.toList()));
        return vo;
    }

    @Override
    public List<CommunicationThreadVO> listVisitorThreads(Long userId) {
        LambdaQueryWrapper<AlertCommunication> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AlertCommunication::getUserId, userId)
                .orderByAsc(AlertCommunication::getCreateTime)
                .orderByAsc(AlertCommunication::getId);
        List<AlertCommunication> messages = communicationMapper.selectList(wrapper);
        if (messages.isEmpty()) {
            return Collections.emptyList();
        }

        // 按预警分组
        Map<Long, List<AlertCommunication>> byAlert = messages.stream()
                .collect(Collectors.groupingBy(AlertCommunication::getAlertId, LinkedHashMap::new, Collectors.toList()));

        // 批量查疏导师昵称
        Set<Long> alertIds = byAlert.keySet();
        List<AlertRecord> alerts = alertRecordMapper.selectBatchIds(alertIds);
        Map<Long, AlertRecord> alertMap = alerts.stream()
                .collect(Collectors.toMap(AlertRecord::getId, a -> a, (a, b) -> a));

        Set<Long> counselorIds = alerts.stream()
                .map(AlertRecord::getAssignedCounselorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> nameMap = new HashMap<>();
        if (!counselorIds.isEmpty()) {
            nameMap = userMapper.selectBatchIds(counselorIds).stream()
                    .collect(Collectors.toMap(User::getUserId, this::displayName, (a, b) -> a));
        }

        List<CommunicationThreadVO> threads = new ArrayList<>();
        for (Map.Entry<Long, List<AlertCommunication>> entry : byAlert.entrySet()) {
            List<AlertCommunication> list = entry.getValue();
            AlertCommunication last = list.get(list.size() - 1);
            AlertRecord alert = alertMap.get(entry.getKey());
            if (alert == null) {
                continue;
            }
            CommunicationThreadVO thread = new CommunicationThreadVO();
            thread.setAlertId(alert.getId());
            thread.setRiskLevel(alert.getRiskLevel());
            thread.setStatus(alert.getStatus());
            thread.setCounselorName(nameMap.get(alert.getAssignedCounselorId()));
            thread.setLastMessagePreview(AESUtil.decrypt(last.getContent()));
            thread.setLastTime(last.getCreateTime());
            long unread = list.stream()
                    .filter(m -> !"user".equals(m.getSenderType()))
                    .filter(m -> m.getIsRead() != null && m.getIsRead() == 0)
                    .count();
            thread.setUnreadCount((int) unread);
            threads.add(thread);
        }

        // 最近消息优先
        threads.sort(Comparator.comparing(CommunicationThreadVO::getLastTime,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return threads;
    }

    @Override
    public int markRead(Long alertId, Long userId, String role) {
        requireAccess(alertId, userId, role);
        LambdaUpdateWrapper<AlertCommunication> uw = new LambdaUpdateWrapper<>();
        uw.eq(AlertCommunication::getAlertId, alertId)
                .eq(AlertCommunication::getIsRead, 0);
        if ("user".equals(role)) {
            uw.ne(AlertCommunication::getSenderType, "user");
        } else {
            uw.eq(AlertCommunication::getSenderType, "user");
        }
        AlertCommunication update = new AlertCommunication();
        update.setIsRead(1);
        update.setReadAt(LocalDateTime.now());
        return communicationMapper.update(update, uw);
    }

    @Override
    public int countUnread(Long userId, String role) {
        LambdaQueryWrapper<AlertCommunication> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AlertCommunication::getIsRead, 0);
        if ("user".equals(role)) {
            wrapper.eq(AlertCommunication::getUserId, userId)
                    .ne(AlertCommunication::getSenderType, "user");
        } else {
            wrapper.eq(AlertCommunication::getCounselorId, userId)
                    .eq(AlertCommunication::getSenderType, "user");
        }
        return Math.toIntExact(communicationMapper.selectCount(wrapper));
    }

    @Override
    public CommunicationMessageVO handleWsSend(Long alertId, StompPrincipal principal, String content) {
        if (content == null || !StringUtils.hasText(content.trim())) {
            throw new IllegalArgumentException("消息内容不能为空");
        }
        String trimmed = content.trim();
        if (trimmed.length() > 2000) {
            throw new IllegalArgumentException("消息内容过长");
        }
        AlertRecord alert = alertRecordMapper.selectById(alertId);
        if (alert == null) {
            throw new IllegalArgumentException("预警记录不存在");
        }
        String role = principal.getRole();
        String senderType;
        if ("user".equals(role)) {
            if (!alert.getUserId().equals(principal.getUserId())) {
                throw new IllegalArgumentException("无权在该会话中发言");
            }
            senderType = "user";
        } else if ("counselor".equals(role)) {
            if (alert.getAssignedCounselorId() == null
                    || !alert.getAssignedCounselorId().equals(principal.getUserId())) {
                throw new IllegalArgumentException("该预警未分配给你，无法发起沟通");
            }
            senderType = "counselor";
        } else {
            throw new IllegalArgumentException("当前角色不支持在线沟通");
        }
        if (alert.getAssignedCounselorId() == null) {
            throw new IllegalArgumentException("该预警尚未接警，无法沟通");
        }

        AlertCommunication msg = new AlertCommunication();
        msg.setAlertId(alertId);
        msg.setUserId(alert.getUserId());
        msg.setCounselorId(alert.getAssignedCounselorId());
        msg.setSenderType(senderType);
        msg.setContent(AESUtil.encrypt(trimmed));
        msg.setIsRead(0);
        msg.setCreateTime(LocalDateTime.now());
        msg.setUpdateTime(LocalDateTime.now());
        communicationMapper.insert(msg);

        pushToParticipants(alert, msg);
        return toVO(msg, "user".equals(role) ? "user" : "counselor");
    }

    @Override
    public CommunicationMessageVO pushSystemMessage(Long alertId, String content) {
        if (!StringUtils.hasText(content)) {
            throw new IllegalArgumentException("系统消息内容不能为空");
        }
        AlertRecord alert = alertRecordMapper.selectById(alertId);
        if (alert == null) {
            throw new IllegalArgumentException("预警记录不存在");
        }
        if (alert.getAssignedCounselorId() == null) {
            throw new IllegalArgumentException("该预警尚未接警，无法推送系统消息");
        }
        AlertCommunication msg = new AlertCommunication();
        msg.setAlertId(alertId);
        msg.setUserId(alert.getUserId());
        msg.setCounselorId(alert.getAssignedCounselorId());
        msg.setSenderType("system");
        msg.setContent(AESUtil.encrypt(content.trim()));
        msg.setIsRead(0);
        msg.setCreateTime(LocalDateTime.now());
        msg.setUpdateTime(LocalDateTime.now());
        communicationMapper.insert(msg);

        pushToParticipants(alert, msg);
        return toVO(msg, "counselor");
    }

    /**
     * 推送给沟通双方（来访者 + 接警疏导师）的私有目的地
     * mine 字段按接收方视角分别计算，避免双方收到相同的“是否本人”标志
     */
    private void pushToParticipants(AlertRecord alert, AlertCommunication msg) {
        String dest = "/queue/comm/" + alert.getId();
        CommunicationMessageVO userVO = toVO(msg, "user");
        CommunicationMessageVO counselorVO = toVO(msg, "counselor");
        try {
            messagingTemplate.convertAndSendToUser(String.valueOf(alert.getUserId()), dest, userVO);
        } catch (Exception e) {
            log.warn("推送消息到来访者失败: alertId={}, userId={}", alert.getId(), alert.getUserId(), e);
        }
        if (alert.getAssignedCounselorId() != null) {
            try {
                messagingTemplate.convertAndSendToUser(String.valueOf(alert.getAssignedCounselorId()), dest, counselorVO);
            } catch (Exception e) {
                log.warn("推送消息到疏导师失败: alertId={}, counselorId={}",
                        alert.getId(), alert.getAssignedCounselorId(), e);
            }
        }
    }

    private AlertRecord requireAccess(Long alertId, Long userId, String role) {
        AlertRecord alert = alertRecordMapper.selectById(alertId);
        if (alert == null) {
            throw new IllegalArgumentException("预警记录不存在");
        }
        if ("user".equals(role)) {
            if (!alert.getUserId().equals(userId)) {
                throw new IllegalArgumentException("无权访问该沟通会话");
            }
        } else if ("counselor".equals(role)) {
            if (alert.getAssignedCounselorId() == null
                    || !alert.getAssignedCounselorId().equals(userId)) {
                throw new IllegalArgumentException("该预警未分配给你，无法访问");
            }
        }
        // admin：仅作监管放行，不直接参与沟通（发送在 handleWsSend 中已拒绝）
        return alert;
    }

    private CommunicationMessageVO toVO(AlertCommunication m, String myRole) {
        CommunicationMessageVO vo = new CommunicationMessageVO();
        vo.setId(m.getId());
        vo.setAlertId(m.getAlertId());
        vo.setSenderType(m.getSenderType());
        vo.setContent(AESUtil.decrypt(m.getContent()));
        vo.setMine("user".equals(myRole) ? "user".equals(m.getSenderType()) : "counselor".equals(m.getSenderType()));
        vo.setIsRead(m.getIsRead());
        vo.setCreateTime(m.getCreateTime());
        return vo;
    }

    /**
     * 脱敏：仅展示来访者编号
     */
    private String maskUserCode(Long userId) {
        if (userId == null) {
            return "U------";
        }
        return "U" + String.format("%06d", userId);
    }

    private String displayName(User user) {
        if (user == null) {
            return "疏导师";
        }
        if (StringUtils.hasText(user.getNickname())) {
            return user.getNickname();
        }
        return user.getUsername();
    }
}


