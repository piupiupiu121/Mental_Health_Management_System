package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertCommunication;
import com.mindbridge.entity.AlertFollowUp;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.CaseFeedback;
import com.mindbridge.exception.ForbiddenException;
import com.mindbridge.mapper.AlertCommunicationMapper;
import com.mindbridge.mapper.AlertFollowUpMapper;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.CaseFeedbackMapper;
import com.mindbridge.service.WorkStatisticsService;
import com.mindbridge.vo.WorkStatisticsVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 基于预警、跟进、沟通和案例反馈数据实时聚合个人工作统计。 */
@Service
public class WorkStatisticsServiceImpl implements WorkStatisticsService {

    private static final Set<String> COMPLETE_ACTIONS = Set.of("FOLLOW_UP", "RETURN_VISIT", "CLOSE");

    @Autowired
    private AlertRecordMapper alertRecordMapper;

    @Autowired
    private AlertFollowUpMapper followUpMapper;

    @Autowired
    private AlertCommunicationMapper communicationMapper;

    @Autowired
    private CaseFeedbackMapper feedbackMapper;

    @Override
    public WorkStatisticsVO getStatistics(Long userId, String role, int days) {
        if (!"counselor".equalsIgnoreCase(role) && !"admin".equalsIgnoreCase(role)) {
            throw new ForbiddenException("仅疏导师或管理员可查看工作统计");
        }
        if (userId == null) {
            throw new IllegalArgumentException("当前用户信息无效");
        }

        int rangeDays = Math.max(7, Math.min(days, 365));
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(rangeDays - 1L);
        LocalDateTime periodStart = startDate.atStartOfDay();
        LocalDateTime periodEndExclusive = endDate.plusDays(1).atStartOfDay();
        LocalDateTime now = LocalDateTime.now();
        boolean personal = "counselor".equalsIgnoreCase(role);

        List<AlertRecord> alerts = loadAlerts(userId, personal);
        List<Long> alertIds = alerts.stream().map(AlertRecord::getId).collect(Collectors.toList());
        List<AlertFollowUp> actions = loadActions(alertIds, userId, personal);
        List<AlertCommunication> communications = loadCommunications(alertIds, userId, personal);
        List<CaseFeedback> feedbacks = loadFeedbacks(userId, personal);

        Map<Long, AlertRecord> alertMap = alerts.stream()
                .collect(Collectors.toMap(AlertRecord::getId, a -> a, (a, b) -> a));
        Map<Long, List<AlertFollowUp>> actionsByAlert = actions.stream()
                .collect(Collectors.groupingBy(AlertFollowUp::getAlertId, LinkedHashMap::new, Collectors.toList()));

        WorkStatisticsVO result = new WorkStatisticsVO();
        result.setGeneratedAt(now);
        result.setRange(buildRange(startDate, endDate, rangeDays));
        result.setOverview(buildOverview(alerts, actions, communications, actionsByAlert, now));
        result.setPeriod(buildPeriodSummary(alerts, actions, communications, periodStart, periodEndExclusive));
        result.setTrend(buildTrend(alerts, actions, communications, startDate, rangeDays,
                periodStart, periodEndExclusive));
        result.setRiskDistribution(buildRiskDistribution(alerts));
        result.setActionDistribution(buildActionDistribution(actions));
        result.setFeedback(buildFeedbackMetrics(feedbacks));
        result.setRecentActions(buildRecentActions(actions, alertMap));
        return result;
    }

    private List<AlertRecord> loadAlerts(Long userId, boolean personal) {
        LambdaQueryWrapper<AlertRecord> wrapper = new LambdaQueryWrapper<>();
        if (personal) {
            wrapper.eq(AlertRecord::getAssignedCounselorId, userId);
        }
        wrapper.orderByDesc(AlertRecord::getCreateTime);
        return alertRecordMapper.selectList(wrapper);
    }

    private List<AlertFollowUp> loadActions(List<Long> alertIds, Long userId, boolean personal) {
        if (alertIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<AlertFollowUp> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(AlertFollowUp::getAlertId, alertIds);
        if (personal) {
            wrapper.eq(AlertFollowUp::getCounselorId, userId);
        }
        wrapper.orderByAsc(AlertFollowUp::getCreateTime).orderByAsc(AlertFollowUp::getId);
        return followUpMapper.selectList(wrapper);
    }

    private List<AlertCommunication> loadCommunications(List<Long> alertIds, Long userId, boolean personal) {
        if (alertIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<AlertCommunication> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(AlertCommunication::getAlertId, alertIds)
                .eq(AlertCommunication::getSenderType, "counselor");
        if (personal) {
            wrapper.eq(AlertCommunication::getCounselorId, userId);
        }
        wrapper.orderByAsc(AlertCommunication::getCreateTime).orderByAsc(AlertCommunication::getId);
        return communicationMapper.selectList(wrapper);
    }

    private List<CaseFeedback> loadFeedbacks(Long userId, boolean personal) {
        LambdaQueryWrapper<CaseFeedback> wrapper = new LambdaQueryWrapper<>();
        if (personal) {
            wrapper.eq(CaseFeedback::getCounselorId, userId);
        }
        wrapper.orderByDesc(CaseFeedback::getLastSubmittedAt);
        return feedbackMapper.selectList(wrapper);
    }

    private WorkStatisticsVO.Range buildRange(LocalDate startDate, LocalDate endDate, int days) {
        WorkStatisticsVO.Range range = new WorkStatisticsVO.Range();
        range.setStartDate(startDate);
        range.setEndDate(endDate);
        range.setDays(days);
        return range;
    }

    private WorkStatisticsVO.Overview buildOverview(List<AlertRecord> alerts,
                                                     List<AlertFollowUp> actions,
                                                     List<AlertCommunication> communications,
                                                     Map<Long, List<AlertFollowUp>> actionsByAlert,
                                                     LocalDateTime now) {
        long totalCases = alerts.size();
        long processingCases = alerts.stream().filter(a -> "processing".equals(a.getStatus())).count();
        long closedCases = alerts.stream().filter(a -> "closed".equals(a.getStatus())).count();
        long pendingReturnVisits = 0;
        long overdueReturnVisits = 0;

        for (AlertRecord alert : alerts) {
            if (!"processing".equals(alert.getStatus())) {
                continue;
            }
            List<AlertFollowUp> alertActions = actionsByAlert.getOrDefault(alert.getId(), Collections.emptyList());
            AlertFollowUp anchor = latestReminder(alertActions);
            if (anchor == null || isReminderCompleted(anchor, alertActions)) {
                continue;
            }
            if (anchor.getNextCallbackTime().isAfter(now)) {
                pendingReturnVisits++;
            } else {
                overdueReturnVisits++;
            }
        }

        List<Double> handlingHours = alerts.stream()
                .filter(a -> "closed".equals(a.getStatus()) && a.getHandledAt() != null && a.getClosedAt() != null)
                .map(a -> Duration.between(a.getHandledAt(), a.getClosedAt()).toMinutes() / 60.0)
                .filter(hours -> hours >= 0)
                .collect(Collectors.toList());

        WorkStatisticsVO.Overview overview = new WorkStatisticsVO.Overview();
        overview.setTotalCases(totalCases);
        overview.setProcessingCases(processingCases);
        overview.setClosedCases(closedCases);
        overview.setTotalActions((long) actions.size());
        overview.setTotalCommunications((long) communications.size());
        overview.setPendingReturnVisits(pendingReturnVisits);
        overview.setOverdueReturnVisits(overdueReturnVisits);
        overview.setCompletionRate(roundOneDecimal(totalCases == 0 ? 0 : closedCases * 100.0 / totalCases));
        overview.setAverageHandlingHours(roundOneDecimal(handlingHours.stream()
                .mapToDouble(Double::doubleValue).average().orElse(0)));
        return overview;
    }

    private WorkStatisticsVO.PeriodSummary buildPeriodSummary(List<AlertRecord> alerts,
                                                              List<AlertFollowUp> actions,
                                                              List<AlertCommunication> communications,
                                                              LocalDateTime periodStart,
                                                              LocalDateTime periodEndExclusive) {
        List<AlertFollowUp> periodActions = actions.stream()
                .filter(a -> inRange(a.getCreateTime(), periodStart, periodEndExclusive))
                .collect(Collectors.toList());
        long communicationCount = communications.stream()
                .filter(c -> inRange(c.getCreateTime(), periodStart, periodEndExclusive))
                .count();
        long closedCases = alerts.stream()
                .filter(a -> "closed".equals(a.getStatus()) && inRange(a.getClosedAt(), periodStart, periodEndExclusive))
                .count();

        WorkStatisticsVO.PeriodSummary period = new WorkStatisticsVO.PeriodSummary();
        period.setFollowUps(countAction(periodActions, "FOLLOW_UP"));
        period.setReturnVisits(countAction(periodActions, "RETURN_VISIT"));
        period.setEscalations(countAction(periodActions, "ESCALATION"));
        period.setClosedCases(closedCases);
        period.setCommunications(communicationCount);
        period.setTotalWorkCount((long) periodActions.size() + communicationCount);
        return period;
    }

    private List<WorkStatisticsVO.TrendPoint> buildTrend(List<AlertRecord> alerts,
                                                         List<AlertFollowUp> actions,
                                                         List<AlertCommunication> communications,
                                                         LocalDate startDate,
                                                         int days,
                                                         LocalDateTime periodStart,
                                                         LocalDateTime periodEndExclusive) {
        Map<LocalDate, WorkStatisticsVO.TrendPoint> points = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            WorkStatisticsVO.TrendPoint point = new WorkStatisticsVO.TrendPoint();
            point.setDate(startDate.plusDays(i));
            point.setFollowUps(0L);
            point.setReturnVisits(0L);
            point.setEscalations(0L);
            point.setClosedCases(0L);
            point.setCommunications(0L);
            points.put(point.getDate(), point);
        }

        for (AlertFollowUp action : actions) {
            if (!inRange(action.getCreateTime(), periodStart, periodEndExclusive)) {
                continue;
            }
            WorkStatisticsVO.TrendPoint point = points.get(action.getCreateTime().toLocalDate());
            if (point == null) {
                continue;
            }
            switch (action.getActionType()) {
                case "FOLLOW_UP" -> point.setFollowUps(point.getFollowUps() + 1);
                case "RETURN_VISIT" -> point.setReturnVisits(point.getReturnVisits() + 1);
                case "ESCALATION" -> point.setEscalations(point.getEscalations() + 1);
                default -> { }
            }
        }

        for (AlertCommunication communication : communications) {
            if (!inRange(communication.getCreateTime(), periodStart, periodEndExclusive)) {
                continue;
            }
            WorkStatisticsVO.TrendPoint point = points.get(communication.getCreateTime().toLocalDate());
            if (point != null) {
                point.setCommunications(point.getCommunications() + 1);
            }
        }

        for (AlertRecord alert : alerts) {
            if (!"closed".equals(alert.getStatus()) || !inRange(alert.getClosedAt(), periodStart, periodEndExclusive)) {
                continue;
            }
            WorkStatisticsVO.TrendPoint point = points.get(alert.getClosedAt().toLocalDate());
            if (point != null) {
                point.setClosedCases(point.getClosedCases() + 1);
            }
        }
        return new ArrayList<>(points.values());
    }

    private List<WorkStatisticsVO.DistributionItem> buildRiskDistribution(List<AlertRecord> alerts) {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("high", alerts.stream().filter(a -> "high".equals(a.getRiskLevel())).count());
        counts.put("medium", alerts.stream().filter(a -> "medium".equals(a.getRiskLevel())).count());
        counts.put("low", alerts.stream().filter(a -> "low".equals(a.getRiskLevel())).count());

        Map<String, String> labels = Map.of("high", "高风险", "medium", "中风险", "low", "低风险");
        return counts.entrySet().stream()
                .map(entry -> distribution(entry.getKey(), labels.get(entry.getKey()), entry.getValue()))
                .collect(Collectors.toList());
    }

    private List<WorkStatisticsVO.DistributionItem> buildActionDistribution(List<AlertFollowUp> actions) {
        Map<String, String> labels = Map.of(
                "FOLLOW_UP", "跟进记录",
                "RETURN_VISIT", "完成回访",
                "ESCALATION", "转介升级",
                "CLOSE", "结案"
        );
        return List.of("FOLLOW_UP", "RETURN_VISIT", "ESCALATION", "CLOSE").stream()
                .map(key -> distribution(key, labels.get(key), countAction(actions, key)))
                .collect(Collectors.toList());
    }

    private WorkStatisticsVO.DistributionItem distribution(String key, String name, Long value) {
        WorkStatisticsVO.DistributionItem item = new WorkStatisticsVO.DistributionItem();
        item.setKey(key);
        item.setName(name);
        item.setValue(value);
        return item;
    }

    private WorkStatisticsVO.FeedbackMetrics buildFeedbackMetrics(List<CaseFeedback> feedbacks) {
        WorkStatisticsVO.FeedbackMetrics metrics = new WorkStatisticsVO.FeedbackMetrics();
        metrics.setCount((long) feedbacks.size());
        metrics.setAverageOverall(average(feedbacks, CaseFeedback::getOverallScore));
        metrics.setAverageResponseSpeed(average(feedbacks, CaseFeedback::getResponseSpeedScore));
        metrics.setAverageProfessionalism(average(feedbacks, CaseFeedback::getProfessionalismScore));
        metrics.setAverageCommunication(average(feedbacks, CaseFeedback::getCommunicationScore));
        metrics.setAverageHelpfulness(average(feedbacks, CaseFeedback::getHelpfulnessScore));
        return metrics;
    }

    private List<WorkStatisticsVO.RecentAction> buildRecentActions(List<AlertFollowUp> actions,
                                                                   Map<Long, AlertRecord> alertMap) {
        return actions.stream()
                .sorted((a, b) -> {
                    int compared = compareDateTimeDesc(a.getCreateTime(), b.getCreateTime());
                    return compared != 0 ? compared : Long.compare(nullSafeId(b.getId()), nullSafeId(a.getId()));
                })
                .limit(10)
                .map(action -> {
                    WorkStatisticsVO.RecentAction item = new WorkStatisticsVO.RecentAction();
                    item.setId(action.getId());
                    item.setAlertId(action.getAlertId());
                    item.setActionType(action.getActionType());
                    item.setContent(action.getFollowUpContent());
                    item.setCreateTime(action.getCreateTime());
                    AlertRecord alert = alertMap.get(action.getAlertId());
                    if (alert != null) {
                        item.setUserCode(maskUserCode(alert.getUserId()));
                    }
                    return item;
                })
                .collect(Collectors.toList());
    }

    private AlertFollowUp latestReminder(List<AlertFollowUp> actions) {
        AlertFollowUp latest = null;
        for (AlertFollowUp action : actions) {
            if (action.getNextCallbackTime() == null) {
                continue;
            }
            if (latest == null
                    || action.getNextCallbackTime().isAfter(latest.getNextCallbackTime())
                    || (action.getNextCallbackTime().equals(latest.getNextCallbackTime())
                    && nullSafeId(action.getId()) > nullSafeId(latest.getId()))) {
                latest = action;
            }
        }
        return latest;
    }

    private boolean isReminderCompleted(AlertFollowUp anchor, List<AlertFollowUp> actions) {
        return actions.stream().anyMatch(action -> !Objects.equals(action.getId(), anchor.getId())
                && COMPLETE_ACTIONS.contains(action.getActionType())
                && action.getCreateTime() != null
                && anchor.getCreateTime() != null
                && action.getCreateTime().isAfter(anchor.getCreateTime()));
    }

    private long countAction(List<AlertFollowUp> actions, String type) {
        return actions.stream().filter(action -> type.equals(action.getActionType())).count();
    }

    private Double average(List<CaseFeedback> feedbacks, Function<CaseFeedback, Integer> getter) {
        return roundOneDecimal(feedbacks.stream()
                .map(getter)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0));
    }

    private int compareDateTimeDesc(LocalDateTime left, LocalDateTime right) {
        if (left == null && right == null) {
            return 0;
        }
        if (left == null) {
            return 1;
        }
        if (right == null) {
            return -1;
        }
        return right.compareTo(left);
    }

    private boolean inRange(LocalDateTime time, LocalDateTime start, LocalDateTime endExclusive) {
        return time != null && !time.isBefore(start) && time.isBefore(endExclusive);
    }

    private long nullSafeId(Long id) {
        return id == null ? Long.MIN_VALUE : id;
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private String maskUserCode(Long userId) {
        return userId == null ? "U------" : "U" + String.format("%06d", userId);
    }
}