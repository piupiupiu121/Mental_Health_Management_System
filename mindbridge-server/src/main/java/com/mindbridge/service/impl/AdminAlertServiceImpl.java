package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mindbridge.entity.AlertCommunication;
import com.mindbridge.entity.AlertFollowUp;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.AlertTransferLog;
import com.mindbridge.entity.CaseFeedback;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AlertCommunicationMapper;
import com.mindbridge.mapper.AlertFollowUpMapper;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.AlertTransferLogMapper;
import com.mindbridge.mapper.CaseFeedbackMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.AdminAlertService;
import com.mindbridge.service.CommunicationService;
import com.mindbridge.vo.AdminAlertDetailVO;
import com.mindbridge.vo.AdminAlertStatsVO;
import com.mindbridge.vo.AdminAlertVO;
import com.mindbridge.vo.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AdminAlertServiceImpl implements AdminAlertService {

    private static final Pattern USER_CODE_PATTERN = Pattern.compile("^U(\\d+)$", Pattern.CASE_INSENSITIVE);
    private static final Set<String> OPEN_STATUSES = Set.of("pending", "processing");

    @Autowired private AlertRecordMapper alertRecordMapper;
    @Autowired private AlertFollowUpMapper followUpMapper;
    @Autowired private AlertTransferLogMapper transferLogMapper;
    @Autowired private AlertCommunicationMapper communicationMapper;
    @Autowired private CaseFeedbackMapper feedbackMapper;
    @Autowired private UserMapper userMapper;
    @Autowired private CommunicationService communicationService;

    @Override
    public PageResult<AdminAlertVO> list(String riskLevel, String status, Long counselorId, String keyword,
                                         LocalDate startDate, LocalDate endDate, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = Math.max(1, Math.min(size, 100));
        LambdaQueryWrapper<AlertRecord> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(riskLevel)) wrapper.eq(AlertRecord::getRiskLevel, riskLevel.trim());
        if (StringUtils.hasText(status)) wrapper.eq(AlertRecord::getStatus, status.trim());
        if (counselorId != null) wrapper.eq(AlertRecord::getAssignedCounselorId, counselorId);
        if (startDate != null) wrapper.ge(AlertRecord::getCreateTime, startDate.atStartOfDay());
        if (endDate != null) wrapper.le(AlertRecord::getCreateTime, endDate.atTime(LocalTime.MAX));
        if (StringUtils.hasText(keyword)) {
            String value = keyword.trim();
            Matcher matcher = USER_CODE_PATTERN.matcher(value);
            if (matcher.matches()) {
                wrapper.eq(AlertRecord::getUserId, Long.parseLong(matcher.group(1)));
            } else {
                wrapper.and(w -> w.like(AlertRecord::getTriggerContent, value)
                        .or().like(AlertRecord::getRiskKeywords, value)
                        .or().like(AlertRecord::getJudgeBasis, value));
            }
        }
        wrapper.orderByAsc(AlertRecord::getStatus).orderByDesc(AlertRecord::getCreateTime);

        Page<AlertRecord> result = alertRecordMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<AlertRecord> records = result.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(pageNo, pageSize, result.getTotal(), Collections.emptyList());
        }
        List<Long> alertIds = records.stream().map(AlertRecord::getId).collect(Collectors.toList());
        Map<Long, Long> followUpCounts = followUpMapper.selectList(new LambdaQueryWrapper<AlertFollowUp>()
                        .in(AlertFollowUp::getAlertId, alertIds))
                .stream().collect(Collectors.groupingBy(AlertFollowUp::getAlertId, Collectors.counting()));
        List<AlertCommunication> messages = communicationMapper.selectList(new LambdaQueryWrapper<AlertCommunication>()
                .in(AlertCommunication::getAlertId, alertIds));
        Map<Long, Long> unreadCounts = messages.stream()
                .filter(message -> Integer.valueOf(0).equals(message.getIsRead()))
                .collect(Collectors.groupingBy(AlertCommunication::getAlertId, Collectors.counting()));
        Map<Long, String> counselorNames = counselorNames(records);
        List<AdminAlertVO> items = records.stream()
                .map(record -> toVO(record, counselorNames, followUpCounts, unreadCounts))
                .collect(Collectors.toList());
        return PageResult.of(pageNo, pageSize, result.getTotal(), items);
    }

    @Override
    public AdminAlertStatsVO stats() {
        List<AlertRecord> records = alertRecordMapper.selectList(null);
        AdminAlertStatsVO stats = new AdminAlertStatsVO();
        stats.setTotal((long) records.size());
        stats.setPending(records.stream().filter(r -> "pending".equals(r.getStatus())).count());
        stats.setProcessing(records.stream().filter(r -> "processing".equals(r.getStatus())).count());
        stats.setClosed(records.stream().filter(r -> "closed".equals(r.getStatus())).count());
        stats.setIgnored(records.stream().filter(r -> "ignored".equals(r.getStatus())).count());
        stats.setHighRiskPending(records.stream()
                .filter(r -> "high".equals(r.getRiskLevel()))
                .filter(r -> OPEN_STATUSES.contains(r.getStatus()))
                .count());
        return stats;
    }

    @Override
    public AdminAlertDetailVO detail(Long alertId) {
        AlertRecord alert = requireAlert(alertId);
        User counselor = alert.getAssignedCounselorId() == null ? null : userMapper.selectById(alert.getAssignedCounselorId());
        List<AlertFollowUp> followUps = followUpMapper.selectList(new LambdaQueryWrapper<AlertFollowUp>()
                .eq(AlertFollowUp::getAlertId, alertId)
                .orderByDesc(AlertFollowUp::getCreateTime).orderByDesc(AlertFollowUp::getId));
        List<AlertTransferLog> transfers = transferLogMapper.selectList(new LambdaQueryWrapper<AlertTransferLog>()
                .eq(AlertTransferLog::getAlertId, alertId)
                .orderByDesc(AlertTransferLog::getCreateTime).orderByDesc(AlertTransferLog::getId));
        Set<Long> operatorIds = followUps.stream().map(AlertFollowUp::getCounselorId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        operatorIds.addAll(transfers.stream().map(AlertTransferLog::getOperatorId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, String> operatorNames = operatorNames(operatorIds);
        List<AdminAlertDetailVO.TimelineItem> timeline = new ArrayList<>();
        for (AlertFollowUp action : followUps) {
            AdminAlertDetailVO.TimelineItem item = new AdminAlertDetailVO.TimelineItem();
            item.setId(action.getId());
            item.setType("FOLLOW_UP");
            item.setTitle(actionLabel(action.getActionType()));
            item.setContent(action.getFollowUpContent());
            item.setOperatorName(operatorNames.getOrDefault(action.getCounselorId(), "处理人"));
            item.setCreateTime(action.getCreateTime());
            timeline.add(item);
        }
        for (AlertTransferLog transfer : transfers) {
            AdminAlertDetailVO.TimelineItem item = new AdminAlertDetailVO.TimelineItem();
            item.setId(transfer.getId());
            item.setType("TRANSFER");
            item.setTitle("案例转派");
            item.setContent(transfer.getReason());
            item.setOperatorName(operatorNames.getOrDefault(transfer.getOperatorId(), "管理员"));
            item.setCreateTime(transfer.getCreateTime());
            timeline.add(item);
        }
        timeline.sort(Comparator.comparing(AdminAlertDetailVO.TimelineItem::getCreateTime,
                Comparator.nullsLast(Comparator.reverseOrder())));

        List<AlertCommunication> messages = communicationMapper.selectList(new LambdaQueryWrapper<AlertCommunication>()
                .eq(AlertCommunication::getAlertId, alertId));
        AdminAlertDetailVO detail = new AdminAlertDetailVO();
        detail.setId(alert.getId());
        detail.setUserCode(maskUserCode(alert.getUserId()));
        detail.setRiskLevel(alert.getRiskLevel());
        detail.setStatus(alert.getStatus());
        detail.setTriggerContent(alert.getTriggerContent());
        detail.setRiskKeywords(alert.getRiskKeywords());
        detail.setJudgeBasis(alert.getJudgeBasis());
        detail.setCounselorId(alert.getAssignedCounselorId());
        detail.setCounselorName(displayName(counselor));
        detail.setCreateTime(alert.getCreateTime());
        detail.setHandledAt(alert.getHandledAt());
        detail.setClosedAt(alert.getClosedAt());
        detail.setCommunicationCount((long) messages.size());
        detail.setUnreadCount(messages.stream().filter(m -> Integer.valueOf(0).equals(m.getIsRead())).count());
        detail.setTimeline(timeline);
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assign(Long alertId, Long counselorId, Long operatorId, String reason) {
        AlertRecord alert = requireAlert(alertId);
        requireOpen(alert);
        User counselor = userMapper.selectById(counselorId);
        if (counselor == null || !"counselor".equals(counselor.getRole()) || !Integer.valueOf(1).equals(counselor.getStatus())) {
            throw new IllegalArgumentException("目标疏导师不存在或已停用");
        }
        if (Objects.equals(alert.getAssignedCounselorId(), counselorId)) {
            throw new IllegalArgumentException("该案例已分配给目标疏导师");
        }
        Long previousCounselorId = alert.getAssignedCounselorId();
        AlertRecord update = new AlertRecord();
        update.setId(alertId);
        update.setAssignedCounselorId(counselorId);
        if ("pending".equals(alert.getStatus())) {
            update.setStatus("processing");
            update.setHandledAt(LocalDateTime.now());
        }
        alertRecordMapper.updateById(update);

        CaseFeedback feedback = feedbackMapper.selectOne(new LambdaQueryWrapper<CaseFeedback>()
                .eq(CaseFeedback::getAlertId, alertId));
        if (feedback != null) {
            feedback.setCounselorId(counselorId);
            if ("pending".equals(feedback.getStatus())) feedback.setStatus("read");
            feedback.setUpdateTime(LocalDateTime.now());
            feedbackMapper.updateById(feedback);
        }
        AlertTransferLog log = new AlertTransferLog();
        log.setAlertId(alertId);
        log.setFeedbackId(feedback == null ? null : feedback.getId());
        log.setFromCounselorId(previousCounselorId);
        log.setToCounselorId(counselorId);
        log.setOperatorId(operatorId);
        log.setReason(StringUtils.hasText(reason) ? reason.trim() : null);
        log.setCreateTime(LocalDateTime.now());
        transferLogMapper.insert(log);
        communicationService.pushSystemMessage(alertId,
                previousCounselorId == null ? "平台已为你的案例安排疏导师，请留意后续沟通。" : "平台已调整你的案例负责疏导师，请留意后续沟通。");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long alertId, Long operatorId, String reason) {
        AlertRecord alert = requireAlert(alertId);
        requireOpen(alert);
        AlertFollowUp record = new AlertFollowUp();
        record.setAlertId(alertId);
        record.setCounselorId(operatorId);
        record.setActionType("CLOSE");
        record.setFollowUpContent(reason.trim());
        followUpMapper.insert(record);
        AlertRecord update = new AlertRecord();
        update.setId(alertId);
        update.setStatus("closed");
        update.setClosedAt(LocalDateTime.now());
        if (alert.getHandledAt() == null) update.setHandledAt(LocalDateTime.now());
        alertRecordMapper.updateById(update);
        communicationService.pushSystemMessage(alertId, "平台已完成该案例处理并结案。\n结案说明：" + reason.trim());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ignore(Long alertId, Long operatorId, String reason) {
        AlertRecord alert = requireAlert(alertId);
        requireOpen(alert);
        AlertFollowUp record = new AlertFollowUp();
        record.setAlertId(alertId);
        record.setCounselorId(operatorId);
        record.setActionType("IGNORE");
        record.setFollowUpContent(reason.trim());
        followUpMapper.insert(record);
        AlertRecord update = new AlertRecord();
        update.setId(alertId);
        update.setStatus("ignored");
        if (alert.getHandledAt() == null) update.setHandledAt(LocalDateTime.now());
        alertRecordMapper.updateById(update);
    }

    private AlertRecord requireAlert(Long alertId) {
        AlertRecord alert = alertId == null ? null : alertRecordMapper.selectById(alertId);
        if (alert == null) throw new IllegalArgumentException("预警记录不存在");
        return alert;
    }

    private void requireOpen(AlertRecord alert) {
        if (!OPEN_STATUSES.contains(alert.getStatus())) {
            throw new IllegalArgumentException("该预警已结案、已忽略或状态不可操作");
        }
    }

    private Map<Long, String> counselorNames(List<AlertRecord> records) {
        Set<Long> ids = records.stream().map(AlertRecord::getAssignedCounselorId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        return operatorNames(ids);
    }

    private Map<Long, String> operatorNames(Set<Long> ids) {
        if (ids.isEmpty()) return Collections.emptyMap();
        return userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(User::getUserId, this::displayName, (a, b) -> a));
    }

    private AdminAlertVO toVO(AlertRecord record, Map<Long, String> counselorNames,
                              Map<Long, Long> followUpCounts, Map<Long, Long> unreadCounts) {
        AdminAlertVO vo = new AdminAlertVO();
        vo.setId(record.getId());
        vo.setUserCode(maskUserCode(record.getUserId()));
        vo.setRiskLevel(record.getRiskLevel());
        vo.setStatus(record.getStatus());
        vo.setTriggerContent(record.getTriggerContent());
        vo.setRiskKeywords(record.getRiskKeywords());
        vo.setJudgeBasis(record.getJudgeBasis());
        vo.setCounselorId(record.getAssignedCounselorId());
        vo.setCounselorName(counselorNames.get(record.getAssignedCounselorId()));
        vo.setCreateTime(record.getCreateTime());
        vo.setHandledAt(record.getHandledAt());
        vo.setClosedAt(record.getClosedAt());
        vo.setFollowUpCount(followUpCounts.getOrDefault(record.getId(), 0L));
        vo.setUnreadCount(unreadCounts.getOrDefault(record.getId(), 0L));
        return vo;
    }

    private String actionLabel(String actionType) {
        return Map.of("FOLLOW_UP", "人工跟进", "RETURN_VISIT", "完成回访",
                "ESCALATION", "转介升级", "CLOSE", "结案", "IGNORE", "忽略预警").getOrDefault(actionType, actionType);
    }

    private String displayName(User user) {
        if (user == null) return "未分配";
        return StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getUsername();
    }

    private String maskUserCode(Long userId) {
        return userId == null ? "U------" : "U" + String.format("%06d", userId);
    }
}