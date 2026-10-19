package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.CounselorAlertPushService;
import com.mindbridge.vo.CounselorAlertPushVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/** 通过 STOMP 用户私有队列推送预警给所有启用中的疏导师。 */
@Slf4j
@Service
public class CounselorAlertPushServiceImpl implements CounselorAlertPushService {

    private static final String DESTINATION = "/queue/counselor-alerts";

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Autowired
    private UserMapper userMapper;

    @Override
    public void push(AlertRecord alert) {
        if (alert == null) {
            return;
        }
        List<User> counselors = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "counselor")
                .eq(User::getStatus, 1));
        CounselorAlertPushVO payload = new CounselorAlertPushVO();
        payload.setAlertId(alert.getId());
        payload.setUserCode("U" + String.format("%06d", alert.getUserId()));
        payload.setSourceType(alert.getSourceType());
        payload.setSourceLabel(sourceLabel(alert.getSourceType()));
        payload.setRiskLevel(alert.getRiskLevel());
        payload.setRiskScore(alert.getRiskScore());
        payload.setTriggerContent(alert.getTriggerContent());
        payload.setCreateTime(alert.getCreateTime());
        for (User counselor : counselors) {
            try {
                messagingTemplate.convertAndSendToUser(
                        String.valueOf(counselor.getUserId()), DESTINATION, payload);
            } catch (Exception e) {
                log.warn("[预警推送] 推送给疏导师失败: counselorId={}, alertId={}, error={}",
                        counselor.getUserId(), alert.getId(), e.getMessage());
            }
        }
    }

    private String sourceLabel(String sourceType) {
        if ("emotion_checkin".equals(sourceType)) {
            return "情绪打卡";
        }
        if ("assessment".equals(sourceType)) {
            return "心理测评";
        }
        return "AI 对话";
    }
}
