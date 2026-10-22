package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.CounselorAlertPushService;
import com.mindbridge.util.SensitiveDataMasker;
import com.mindbridge.vo.CounselorAlertPushVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/** 通过 STOMP 用户私有队列推送预警。 */
@Slf4j
@Service
public class CounselorAlertPushServiceImpl implements CounselorAlertPushService {

    private static final String DESTINATION = "/queue/counselor-alerts";

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private SensitiveDataMasker sensitiveDataMasker;

    @Override
    public void pushToCounselor(Long counselorId, AlertRecord alert) {
        if (counselorId == null || alert == null) {
            return;
        }
        pushToCounselors(List.of(counselorId), alert);
    }

    @Override
    public void pushToPublicPool(AlertRecord alert) {
        if (alert == null) {
            return;
        }
        List<User> counselors = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "counselor")
                .eq(User::getStatus, 1));
        pushToCounselors(counselors.stream().map(User::getUserId).toList(), alert);
    }

    private void pushToCounselors(List<Long> counselorIds, AlertRecord alert) {
        CounselorAlertPushVO payload = new CounselorAlertPushVO();
        payload.setAlertId(alert.getId());
        payload.setUserCode("U" + String.format("%06d", alert.getUserId()));
        payload.setSourceType(alert.getSourceType());
        payload.setSourceLabel(sourceLabel(alert.getSourceType()));
        payload.setRiskLevel(alert.getRiskLevel());
        payload.setRiskScore(alert.getRiskScore());
        payload.setIssueType(alert.getIssueType());
        payload.setIntentCode(alert.getIntentCode());
        payload.setIntentSource(alert.getIntentSource());
        payload.setTriggerContent(sensitiveDataMasker.maskNullable(alert.getTriggerContent()));
        payload.setCreateTime(alert.getCreateTime());
        for (Long counselorId : counselorIds) {
            try {
                messagingTemplate.convertAndSendToUser(
                        String.valueOf(counselorId), DESTINATION, payload);
            } catch (Exception e) {
                log.warn("[预警推送] 推送给疏导师失败: counselorId={}, alertId={}, error={}",
                        counselorId, alert.getId(), e.getMessage());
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
