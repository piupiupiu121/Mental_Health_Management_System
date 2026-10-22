package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mindbridge.entity.AlertCommunication;
import com.mindbridge.entity.AlertFollowUp;
import com.mindbridge.entity.AlertQualityFeedback;
import com.mindbridge.entity.RiskIntentAssessment;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.AlertTransferLog;
import com.mindbridge.entity.CaseFeedback;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AlertCommunicationMapper;
import com.mindbridge.mapper.AlertFollowUpMapper;
import com.mindbridge.mapper.AlertQualityFeedbackMapper;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.RiskIntentAssessmentMapper;
import com.mindbridge.mapper.AlertTransferLogMapper;
import com.mindbridge.mapper.CaseFeedbackMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.AdminAlertService;
import com.mindbridge.service.CommunicationService;
import com.mindbridge.vo.AdminAlertDetailVO;
import com.mindbridge.vo.AdminAlertStatsVO;
import com.mindbridge.vo.AdminAlertVO;
import com.mindbridge.vo.AlertQualityStatsVO;
import com.mindbridge.vo.ShadowAssessmentVO;
import com.mindbridge.vo.ShadowEvaluationVO;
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
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AdminAlertServiceImpl implements AdminAlertService {

    private static final Pattern USER_CODE_PATTERN = Pattern.compile("^U(\\d+)$", Pattern.CASE_INSENSITIVE);
    private static final Set<String> OPEN_STATUSES = Set.of("pending", "processing");

    @Autowired private AlertRecordMapper alertRecordMapper;
    @Autowired private AlertQualityFeedbackMapper alertQualityFeedbackMapper;
    @Autowired private RiskIntentAssessmentMapper riskIntentAssessmentMapper;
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
                        .or().like(AlertRecord::getJudgeBasis, value)
                        .or().like(AlertRecord::getIssueType, value));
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
    public AlertQualityStatsVO qualityStats(int days) {
        int safeDays = Math.max(1, Math.min(days, 365));
        LocalDateTime from = LocalDate.now().minusDays(safeDays - 1L).atStartOfDay();
        Long totalAlerts = alertRecordMapper.selectCount(new LambdaQueryWrapper<AlertRecord>()
                .ge(AlertRecord::getCreateTime, from));
        List<AlertQualityFeedback> feedbacks = alertQualityFeedbackMapper.selectList(
                new LambdaQueryWrapper<AlertQualityFeedback>()
                        .ge(AlertQualityFeedback::getCreateTime, from));
        List<RiskIntentAssessment> shadowAssessments = riskIntentAssessmentMapper.selectList(
                new LambdaQueryWrapper<RiskIntentAssessment>()
                        .eq(RiskIntentAssessment::getShadowMode, true)
                        .ge(RiskIntentAssessment::getCreateTime, from));

        long confirmed = feedbacks.stream()
                .filter(item -> "confirmed".equals(item.getFeedbackType())).count();
        long falsePositive = feedbacks.stream()
                .filter(item -> "false_positive".equals(item.getFeedbackType())).count();
        long correctedIntentCount = feedbacks.stream()
                .filter(item -> StringUtils.hasText(item.getCorrectedIntent())).count();
        long correctedRiskLevelCount = feedbacks.stream()
                .filter(item -> StringUtils.hasText(item.getCorrectedRiskLevel())).count();
        long shadowAlertSuggested = shadowAssessments.stream()
                .filter(item -> "alert".equals(item.getShadowDecision())).count();
        long shadowOnlySuggested = shadowAssessments.stream()
                .filter(item -> "alert".equals(item.getShadowDecision()))
                .filter(item -> !"alert".equals(item.getDecision())).count();

        AlertQualityStatsVO stats = new AlertQualityStatsVO();
        stats.setTotalAlerts(totalAlerts == null ? 0L : totalAlerts);
        stats.setTotalFeedback((long) feedbacks.size());
        stats.setConfirmed(confirmed);
        stats.setFalsePositive(falsePositive);
        stats.setFeedbackCoverage(rate(stats.getTotalFeedback(), stats.getTotalAlerts()));
        stats.setConfirmedRate(rate(confirmed, stats.getTotalFeedback()));
        stats.setFalsePositiveRate(rate(falsePositive, stats.getTotalFeedback()));
        stats.setCorrectedIntentCount(correctedIntentCount);
        stats.setCorrectedRiskLevelCount(correctedRiskLevelCount);
        stats.setShadowAssessmentCount((long) shadowAssessments.size());
        stats.setShadowAlertSuggestedCount(shadowAlertSuggested);
        stats.setShadowAlertRate(rate(shadowAlertSuggested, (long) shadowAssessments.size()));
        stats.setShadowOnlySuggestedCount(shadowOnlySuggested);
        stats.setCorrectedIntentDistribution(distribution(
                feedbacks.stream().map(AlertQualityFeedback::getCorrectedIntent).toList()));
        stats.setCorrectedRiskLevelDistribution(distribution(
                feedbacks.stream().map(AlertQualityFeedback::getCorrectedRiskLevel).toList()));
        return stats;
    }

    @Override
    public ShadowEvaluationVO shadowEvaluation(int days, String riskIntent, String modelName,
                                               String promptVersion, int page, int size) {
        int safeDays = Math.max(1, Math.min(days, 365));
        int pageNo = Math.max(1, page);
        int pageSize = Math.max(1, Math.min(size, 100));
        LocalDateTime from = LocalDate.now().minusDays(safeDays - 1L).atStartOfDay();

        LambdaQueryWrapper<RiskIntentAssessment> wrapper = new LambdaQueryWrapper<RiskIntentAssessment>()
                .eq(RiskIntentAssessment::getShadowMode, true)
                .ge(RiskIntentAssessment::getCreateTime, from)
                .orderByDesc(RiskIntentAssessment::getCreateTime);
        if (StringUtils.hasText(riskIntent)) {
            wrapper.eq(RiskIntentAssessment::getShadowRiskIntent,
                    riskIntent.trim().toUpperCase(Locale.ROOT));
        }
        if (StringUtils.hasText(modelName)) {
            wrapper.eq(RiskIntentAssessment::getModelName, modelName.trim());
        }
        if (StringUtils.hasText(promptVersion)) {
            wrapper.eq(RiskIntentAssessment::getPromptVersion, promptVersion.trim());
        }
        List<RiskIntentAssessment> assessments = riskIntentAssessmentMapper.selectList(wrapper);

        Set<Long> alertIds = assessments.stream()
                .map(RiskIntentAssessment::getAlertId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, AlertQualityFeedback> feedbackByAlert = alertIds.isEmpty()
                ? Collections.emptyMap()
                : alertQualityFeedbackMapper.selectList(new LambdaQueryWrapper<AlertQualityFeedback>()
                        .in(AlertQualityFeedback::getAlertId, alertIds))
                .stream().collect(Collectors.toMap(AlertQualityFeedback::getAlertId,
                        Function.identity(), (left, right) -> left));

        long shadowAlertSuggested = assessments.stream()
                .filter(item -> "alert".equals(item.getShadowDecision())).count();
        long shadowOnlySuggested = assessments.stream()
                .filter(item -> "alert".equals(item.getShadowDecision()))
                .filter(item -> !"alert".equals(item.getDecision())).count();
        long correctedSamples = assessments.stream()
                .filter(item -> feedbackByAlert.containsKey(item.getAlertId()))
                .filter(item -> StringUtils.hasText(feedbackByAlert.get(item.getAlertId()).getCorrectedIntent()))
                .count();
        long intentMatchedCount = assessments.stream()
                .filter(item -> intentMatched(item, feedbackByAlert.get(item.getAlertId()))).count();
        long riskLevelCorrectedSamples = assessments.stream()
                .filter(item -> feedbackByAlert.containsKey(item.getAlertId()))
                .filter(item -> StringUtils.hasText(
                        feedbackByAlert.get(item.getAlertId()).getCorrectedRiskLevel()))
                .count();
        long riskLevelMatchedCount = assessments.stream()
                .filter(item -> riskLevelMatched(item, feedbackByAlert.get(item.getAlertId()))).count();

        ShadowEvaluationVO result = new ShadowEvaluationVO();
        result.setTotalAssessments((long) assessments.size());
        result.setShadowAlertSuggested(shadowAlertSuggested);
        result.setShadowOnlySuggested(shadowOnlySuggested);
        result.setShadowAlertRate(rate(shadowAlertSuggested, (long) assessments.size()));
        result.setCorrectedSamples(correctedSamples);
        result.setIntentMatchedCount(intentMatchedCount);
        result.setRiskLevelCorrectedSamples(riskLevelCorrectedSamples);
        result.setRiskLevelMatchedCount(riskLevelMatchedCount);
        result.setIntentMatchRate(rate(intentMatchedCount, correctedSamples));
        result.setRiskLevelMatchRate(rate(riskLevelMatchedCount, riskLevelCorrectedSamples));
        result.setModelBreakdown(modelBreakdown(assessments, feedbackByAlert));
        result.setIntentBreakdown(intentBreakdown(assessments, feedbackByAlert));

        int fromIndex = Math.min((pageNo - 1) * pageSize, assessments.size());
        int toIndex = Math.min(fromIndex + pageSize, assessments.size());
        List<ShadowAssessmentVO> records = assessments.subList(fromIndex, toIndex).stream()
                .map(item -> toShadowAssessment(item, feedbackByAlert.get(item.getAlertId())))
                .collect(Collectors.toList());
        result.setPage(PageResult.of(pageNo, pageSize, assessments.size(), records));
        return result;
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
        detail.setIssueType(alert.getIssueType());
        detail.setIssueConfidence(alert.getIssueConfidence());
        detail.setClassificationSource(alert.getClassificationSource());
        detail.setIntentCode(alert.getIntentCode());
        detail.setIntentConfidence(alert.getIntentConfidence());
        detail.setIntentSource(alert.getIntentSource());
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
        update.setAssignedAt(LocalDateTime.now());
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

    private List<ShadowEvaluationVO.ModelBreakdown> modelBreakdown(
            List<RiskIntentAssessment> assessments,
            Map<Long, AlertQualityFeedback> feedbackByAlert) {
        Map<String, List<RiskIntentAssessment>> grouped = assessments.stream()
                .collect(Collectors.groupingBy(
                        item -> safeText(item.getModelName()) + "|" + safeText(item.getPromptVersion()),
                        LinkedHashMap::new, Collectors.toList()));
        List<ShadowEvaluationVO.ModelBreakdown> result = new ArrayList<>();
        for (List<RiskIntentAssessment> items : grouped.values()) {
            RiskIntentAssessment first = items.get(0);
            long corrected = items.stream()
                    .filter(item -> feedbackByAlert.containsKey(item.getAlertId()))
                    .filter(item -> StringUtils.hasText(
                            feedbackByAlert.get(item.getAlertId()).getCorrectedIntent()))
                    .count();
            long matched = items.stream()
                    .filter(item -> intentMatched(item, feedbackByAlert.get(item.getAlertId())))
                    .count();
            ShadowEvaluationVO.ModelBreakdown item = new ShadowEvaluationVO.ModelBreakdown();
            item.setModelName(first.getModelName());
            item.setPromptVersion(first.getPromptVersion());
            item.setTotal((long) items.size());
            item.setShadowAlertSuggested(items.stream()
                    .filter(value -> "alert".equals(value.getShadowDecision())).count());
            item.setShadowOnlySuggested(items.stream()
                    .filter(value -> "alert".equals(value.getShadowDecision()))
                    .filter(value -> !"alert".equals(value.getDecision())).count());
            item.setCorrectedSamples(corrected);
            item.setIntentMatchedCount(matched);
            item.setIntentMatchRate(rate(matched, corrected));
            result.add(item);
        }
        result.sort((left, right) -> Long.compare(right.getTotal(), left.getTotal()));
        return result;
    }

    private List<ShadowEvaluationVO.IntentBreakdown> intentBreakdown(
            List<RiskIntentAssessment> assessments,
            Map<Long, AlertQualityFeedback> feedbackByAlert) {
        Map<String, List<RiskIntentAssessment>> grouped = assessments.stream()
                .collect(Collectors.groupingBy(item -> safeText(item.getShadowRiskIntent())));
        List<ShadowEvaluationVO.IntentBreakdown> result = new ArrayList<>();
        for (Map.Entry<String, List<RiskIntentAssessment>> entry : grouped.entrySet()) {
            List<RiskIntentAssessment> items = entry.getValue();
            long corrected = items.stream()
                    .filter(item -> feedbackByAlert.containsKey(item.getAlertId()))
                    .filter(item -> StringUtils.hasText(
                            feedbackByAlert.get(item.getAlertId()).getCorrectedIntent()))
                    .count();
            long matched = items.stream()
                    .filter(item -> intentMatched(item, feedbackByAlert.get(item.getAlertId())))
                    .count();
            ShadowEvaluationVO.IntentBreakdown item = new ShadowEvaluationVO.IntentBreakdown();
            item.setRiskIntent(entry.getKey());
            item.setTotal((long) items.size());
            item.setShadowAlertSuggested(items.stream()
                    .filter(value -> "alert".equals(value.getShadowDecision())).count());
            item.setShadowOnlySuggested(items.stream()
                    .filter(value -> "alert".equals(value.getShadowDecision()))
                    .filter(value -> !"alert".equals(value.getDecision())).count());
            item.setCorrectedSamples(corrected);
            item.setIntentMatchedCount(matched);
            item.setIntentMatchRate(rate(matched, corrected));
            result.add(item);
        }
        result.sort((left, right) -> Long.compare(right.getTotal(), left.getTotal()));
        return result;
    }

    private ShadowAssessmentVO toShadowAssessment(RiskIntentAssessment item,
                                                  AlertQualityFeedback feedback) {
        ShadowAssessmentVO vo = new ShadowAssessmentVO();
        vo.setId(item.getId());
        vo.setUserCode(maskUserCode(item.getUserId()));
        vo.setSessionId(item.getSessionId());
        vo.setMessageId(item.getMessageId());
        vo.setAlertId(item.getAlertId());
        vo.setDialogueIntent(item.getDialogueIntent());
        vo.setRiskIntent(item.getRiskIntent());
        vo.setRiskLevel(item.getRiskLevel());
        vo.setRiskScore(item.getRiskScore());
        vo.setConfidence(item.getConfidence());
        vo.setIssueType(item.getIssueType());
        vo.setSubject(item.getSubject());
        vo.setTemporality(item.getTemporality());
        vo.setAssertion(item.getAssertion());
        vo.setImmediacy(item.getImmediacy());
        vo.setDecision(item.getDecision());
        vo.setDecisionSource(item.getDecisionSource());
        vo.setShadowDecision(item.getShadowDecision());
        vo.setShadowRiskIntent(item.getShadowRiskIntent());
        vo.setShadowRiskLevel(item.getShadowRiskLevel());
        vo.setShadowRiskScore(item.getShadowRiskScore());
        vo.setShadowDecisionSource(item.getShadowDecisionSource());
        vo.setEvidenceRedacted(item.getEvidenceRedacted());
        vo.setShadowReasonSummary(item.getShadowReasonSummary());
        vo.setModelName(item.getModelName());
        vo.setPromptVersion(item.getPromptVersion());
        vo.setLatencyMs(item.getLatencyMs());
        vo.setCreateTime(item.getCreateTime());
        if (feedback != null) {
            vo.setCorrectedIntent(feedback.getCorrectedIntent());
            vo.setCorrectedRiskLevel(feedback.getCorrectedRiskLevel());
            if (StringUtils.hasText(feedback.getCorrectedIntent())) {
                vo.setIntentMatched(intentMatched(item, feedback));
            }
            if (StringUtils.hasText(feedback.getCorrectedRiskLevel())) {
                vo.setRiskLevelMatched(riskLevelMatched(item, feedback));
            }
        }
        return vo;
    }

    private boolean intentMatched(RiskIntentAssessment item, AlertQualityFeedback feedback) {
        return feedback != null && StringUtils.hasText(feedback.getCorrectedIntent())
                && feedback.getCorrectedIntent().equals(item.getShadowRiskIntent());
    }

    private boolean riskLevelMatched(RiskIntentAssessment item, AlertQualityFeedback feedback) {
        return feedback != null && StringUtils.hasText(feedback.getCorrectedRiskLevel())
                && feedback.getCorrectedRiskLevel().equals(item.getShadowRiskLevel());
    }

    private String safeText(String value) {
        return StringUtils.hasText(value) ? value : "未记录";
    }

    private Double rate(long numerator, Long denominator) {
        if (denominator == null || denominator == 0) {
            return 0.0;
        }
        return Math.round(numerator * 1000.0 / denominator) / 10.0;
    }

    private List<AlertQualityStatsVO.DistributionItem> distribution(List<String> values) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                counts.merge(value, 1L, Long::sum);
            }
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(entry -> new AlertQualityStatsVO.DistributionItem(entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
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
        vo.setIssueType(record.getIssueType());
        vo.setIssueConfidence(record.getIssueConfidence());
        vo.setClassificationSource(record.getClassificationSource());
        vo.setIntentCode(record.getIntentCode());
        vo.setIntentConfidence(record.getIntentConfidence());
        vo.setIntentSource(record.getIntentSource());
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
