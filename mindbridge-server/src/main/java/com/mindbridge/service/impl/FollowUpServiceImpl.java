package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.dto.CloseCaseRequest;
import com.mindbridge.dto.EscalateRequest;
import com.mindbridge.dto.FollowUpRequest;
import com.mindbridge.dto.ReturnVisitRequest;
import com.mindbridge.entity.AlertCommunication;
import com.mindbridge.entity.AlertFollowUp;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AlertCommunicationMapper;
import com.mindbridge.mapper.AlertFollowUpMapper;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.CommunicationService;
import com.mindbridge.service.FollowUpService;
import com.mindbridge.vo.FollowUpCaseVO;
import com.mindbridge.vo.FollowUpRecordVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 人工跟进服务实现
 */
@Slf4j
@Service
public class FollowUpServiceImpl implements FollowUpService {

    @Autowired
    private AlertRecordMapper alertRecordMapper;

    @Autowired
    private AlertFollowUpMapper followUpMapper;

    @Autowired
    private AlertCommunicationMapper communicationMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private CommunicationService communicationService;

    /** 可视为“已完成本次安排”的动作类型 */
    private static final Set<String> COMPLETE_ACTIONS = Set.of("FOLLOW_UP", "RETURN_VISIT", "CLOSE");

    @Override
    public List<FollowUpCaseVO> listMyCases(Long counselorId, String role) {
        requireRole(role);
        LambdaQueryWrapper<AlertRecord> alertWrapper = new LambdaQueryWrapper<>();
        alertWrapper.eq(AlertRecord::getAssignedCounselorId, counselorId)
                .in(AlertRecord::getStatus, "processing", "closed")
                .orderByDesc(AlertRecord::getCreateTime);
        List<AlertRecord> alerts = alertRecordMapper.selectList(alertWrapper);
        if (alerts.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> alertIds = alerts.stream().map(AlertRecord::getId).collect(Collectors.toList());

        // 跟进记录（升序便于取最后一条）
        LambdaQueryWrapper<AlertFollowUp> recordWrapper = new LambdaQueryWrapper<>();
        recordWrapper.in(AlertFollowUp::getAlertId, alertIds)
                .orderByAsc(AlertFollowUp::getCreateTime)
                .orderByAsc(AlertFollowUp::getId);
        List<AlertFollowUp> allRecords = followUpMapper.selectList(recordWrapper);
        Map<Long, List<AlertFollowUp>> recordsByAlert = allRecords.stream()
                .collect(Collectors.groupingBy(AlertFollowUp::getAlertId, LinkedHashMap::new, Collectors.toList()));

        // 疏导师视角：来访者发来的未读回复数
        Map<Long, Integer> unreadMap = countUnreadByAlert(alertIds);

        LocalDateTime now = LocalDateTime.now();
        List<FollowUpCaseVO> result = new ArrayList<>();
        for (AlertRecord alert : alerts) {
            FollowUpCaseVO vo = new FollowUpCaseVO();
            vo.setAlertId(alert.getId());
            vo.setUserCode(maskUserCode(alert.getUserId()));
            vo.setRiskLevel(alert.getRiskLevel());
            vo.setStatus(alert.getStatus());
            vo.setTriggerContent(alert.getTriggerContent());
            vo.setRiskKeywords(alert.getRiskKeywords());
            vo.setCreateTime(alert.getCreateTime());
            vo.setHandledAt(alert.getHandledAt());
            vo.setClosedAt(alert.getClosedAt());

            List<AlertFollowUp> records = recordsByAlert.getOrDefault(alert.getId(), Collections.emptyList());
            if (!records.isEmpty()) {
                AlertFollowUp last = records.get(records.size() - 1);
                vo.setLastActionType(last.getActionType());
                vo.setLastFollowUpContent(last.getFollowUpContent());
                vo.setLastFollowUpTime(last.getCreateTime());
            }

            // 回访提醒：取最近一条设置了回访时间的记录
            AlertFollowUp anchor = null;
            for (AlertFollowUp r : records) {
                if (r.getNextCallbackTime() == null) {
                    continue;
                }
                if (anchor == null || after(r, anchor)) {
                    anchor = r;
                }
            }
            if (anchor != null) {
                AlertFollowUp anchorRef = anchor;
                vo.setNextRemindAt(anchorRef.getNextCallbackTime());
                boolean completed = records.stream().anyMatch(r ->
                        r != anchorRef
                                && r.getCreateTime() != null
                                && anchorRef.getCreateTime() != null
                                && r.getCreateTime().isAfter(anchorRef.getCreateTime())
                                && COMPLETE_ACTIONS.contains(r.getActionType()));
                boolean due = !anchorRef.getNextCallbackTime().isAfter(now) && !completed;
                vo.setRemindDue(due);
            } else {
                vo.setRemindDue(false);
            }

            vo.setUnreadUserMessages(unreadMap.getOrDefault(alert.getId(), 0));
            result.add(vo);
        }
        return result;
    }

    @Override
    public List<FollowUpRecordVO> listRecords(Long alertId, Long counselorId, String role) {
        requireAssigned(alertId, counselorId, role);
        LambdaQueryWrapper<AlertFollowUp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AlertFollowUp::getAlertId, alertId)
                .orderByDesc(AlertFollowUp::getCreateTime)
                .orderByDesc(AlertFollowUp::getId);
        List<AlertFollowUp> records = followUpMapper.selectList(wrapper);
        return records.stream().map(r -> toRecordVO(r, r.getCounselorId())).collect(Collectors.toList());
    }

    @Override
    public FollowUpRecordVO addFollowUp(Long alertId, Long counselorId, String role, FollowUpRequest request) {
        AlertRecord alert = requireAssigned(alertId, counselorId, role);
        requireOpen(alert);
        AlertFollowUp record = new AlertFollowUp();
        record.setAlertId(alertId);
        record.setCounselorId(counselorId);
        record.setActionType("FOLLOW_UP");
        record.setFollowUpContent(request.getContent().trim());
        record.setNextCallbackTime(request.getRemindAt());
        followUpMapper.insert(record);
        log.info("疏导师填写跟进记录: alertId={}, counselorId={}", alertId, counselorId);
        return toRecordVO(record, counselorId);
    }

    @Override
    public FollowUpRecordVO completeReturnVisit(Long alertId, Long counselorId, String role, ReturnVisitRequest request) {
        AlertRecord alert = requireAssigned(alertId, counselorId, role);
        requireOpen(alert);
        AlertFollowUp record = new AlertFollowUp();
        record.setAlertId(alertId);
        record.setCounselorId(counselorId);
        record.setActionType("RETURN_VISIT");
        record.setFollowUpContent(request.getContent().trim());
        followUpMapper.insert(record);
        log.info("疏导师完成回访: alertId={}, counselorId={}", alertId, counselorId);
        return toRecordVO(record, counselorId);
    }

    @Override
    public FollowUpRecordVO escalate(Long alertId, Long counselorId, String role, EscalateRequest request) {
        AlertRecord alert = requireAssigned(alertId, counselorId, role);
        requireOpen(alert);
        AlertFollowUp record = new AlertFollowUp();
        record.setAlertId(alertId);
        record.setCounselorId(counselorId);
        record.setActionType("ESCALATION");
        record.setFollowUpContent(request.getReason().trim());
        record.setReferralResource(request.getResource().trim());
        followUpMapper.insert(record);

        String typeLabel = "HOSPITAL".equalsIgnoreCase(request.getEscalationType()) ? "专业医院" : "危机热线";
        String pushText = "疏导师已为你转介" + typeLabel + "支持：\n" + request.getResource().trim()
                + "\n\n转介原因：" + request.getReason().trim()
                + "\n\n请及时联系专业人员获取帮助。若情况紧急，请立即拨打 120 或前往就近医院急诊。";
        communicationService.pushSystemMessage(alertId, pushText);
        log.info("疏导师执行转介升级: alertId={}, counselorId={}, type={}", alertId, counselorId, request.getEscalationType());
        return toRecordVO(record, counselorId);
    }

    @Override
    public FollowUpRecordVO closeCase(Long alertId, Long counselorId, String role, CloseCaseRequest request) {
        AlertRecord alert = requireAssigned(alertId, counselorId, role);
        if ("closed".equals(alert.getStatus())) {
            throw new IllegalArgumentException("该预警已结案");
        }
        requireOpen(alert);

        AlertFollowUp record = new AlertFollowUp();
        record.setAlertId(alertId);
        record.setCounselorId(counselorId);
        record.setActionType("CLOSE");
        record.setFollowUpContent(request.getContent().trim());
        followUpMapper.insert(record);

        AlertRecord update = new AlertRecord();
        update.setId(alertId);
        update.setStatus("closed");
        update.setClosedAt(LocalDateTime.now());
        if (alert.getHandledAt() == null) {
            update.setHandledAt(LocalDateTime.now());
        }
        alertRecordMapper.updateById(update);

        String pushText = "本次人工跟进已完成并结案。\n\n结案记录：" + request.getContent().trim()
                + "\n\n如后续仍有需要，可继续使用 AI 对话或在本页面联系疏导师。";
        communicationService.pushSystemMessage(alertId, pushText);
        log.info("疏导师结案: alertId={}, counselorId={}", alertId, counselorId);
        return toRecordVO(record, counselorId);
    }

    /**
     * 统计指定预警下来访者发来的未读消息数
     */
    private Map<Long, Integer> countUnreadByAlert(List<Long> alertIds) {
        LambdaQueryWrapper<AlertCommunication> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(AlertCommunication::getAlertId, alertIds)
                .eq(AlertCommunication::getSenderType, "user")
                .eq(AlertCommunication::getIsRead, 0);
        List<AlertCommunication> unread = communicationMapper.selectList(wrapper);
        Map<Long, Integer> map = new HashMap<>();
        for (AlertCommunication m : unread) {
            map.merge(m.getAlertId(), 1, Integer::sum);
        }
        return map;
    }

    private boolean after(AlertFollowUp a, AlertFollowUp b) {
        if (a.getCreateTime() == null || b.getCreateTime() == null) {
            return a.getId() > b.getId();
        }
        int cmp = a.getCreateTime().compareTo(b.getCreateTime());
        return cmp > 0 || (cmp == 0 && a.getId() > b.getId());
    }

    private AlertRecord requireAssigned(Long alertId, Long counselorId, String role) {
        requireRole(role);
        AlertRecord alert = alertRecordMapper.selectById(alertId);
        if (alert == null) {
            throw new IllegalArgumentException("预警记录不存在");
        }
        if ("counselor".equals(role)) {
            if (alert.getAssignedCounselorId() == null
                    || !alert.getAssignedCounselorId().equals(counselorId)) {
                throw new IllegalArgumentException("该预警未分配给你，无法操作");
            }
        }
        return alert;
    }

    private void requireOpen(AlertRecord alert) {
        if ("closed".equals(alert.getStatus()) || "ignored".equals(alert.getStatus())) {
            throw new IllegalArgumentException("该预警已结案或已忽略，无法继续跟进");
        }
    }

    private void requireRole(String role) {
        if (!"counselor".equals(role) && !"admin".equals(role)) {
            throw new IllegalArgumentException("无权限执行该操作");
        }
    }

    private FollowUpRecordVO toRecordVO(AlertFollowUp record, Long counselorId) {
        FollowUpRecordVO vo = new FollowUpRecordVO();
        vo.setId(record.getId());
        vo.setAlertId(record.getAlertId());
        if (counselorId != null) {
            User counselor = userMapper.selectById(counselorId);
            vo.setCounselorName(displayName(counselor));
        }
        vo.setActionType(record.getActionType());
        vo.setContent(record.getFollowUpContent());
        vo.setReferralResource(record.getReferralResource());
        vo.setNextCallbackTime(record.getNextCallbackTime());
        vo.setCreateTime(record.getCreateTime());
        return vo;
    }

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

