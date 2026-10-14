package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.CaseFeedback;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.CaseFeedbackMapper;
import com.mindbridge.mapper.EmotionCheckinMapper;
import com.mindbridge.mapper.PsychologicalAssessmentMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.AdminDashboardService;
import com.mindbridge.vo.AdminDashboardVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminDashboardServiceImpl implements AdminDashboardService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private AlertRecordMapper alertRecordMapper;

    @Autowired
    private CaseFeedbackMapper feedbackMapper;

    @Autowired
    private PsychologicalAssessmentMapper assessmentMapper;

    @Autowired
    private EmotionCheckinMapper checkinMapper;

    @Override
    public AdminDashboardVO getOverview(int days) {
        int rangeDays = Math.max(7, Math.min(days, 365));
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(rangeDays - 1L);

        long totalUsers = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "user"));
        long activeUsers = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "user").eq(User::getStatus, 1));
        long totalCounselors = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "counselor"));
        long activeCounselors = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "counselor").eq(User::getStatus, 1));

        List<AlertRecord> alerts = alertRecordMapper.selectList(null);
        long pendingAlerts = alerts.stream().filter(a -> "pending".equals(a.getStatus())).count();
        long processingAlerts = alerts.stream().filter(a -> "processing".equals(a.getStatus())).count();
        long closedAlerts = alerts.stream().filter(a -> "closed".equals(a.getStatus())).count();
        long highRiskPending = alerts.stream()
                .filter(a -> "high".equals(a.getRiskLevel()))
                .filter(a -> "pending".equals(a.getStatus()) || "processing".equals(a.getStatus()))
                .count();

        List<CaseFeedback> feedbacks = feedbackMapper.selectList(null);
        double averageScore = feedbacks.stream()
                .map(CaseFeedback::getOverallScore)
                .filter(value -> value != null)
                .mapToInt(Integer::intValue)
                .average().orElse(0);

        AdminDashboardVO.Overview overview = new AdminDashboardVO.Overview();
        overview.setTotalUsers(totalUsers);
        overview.setActiveUsers(activeUsers);
        overview.setTotalCounselors(totalCounselors);
        overview.setActiveCounselors(activeCounselors);
        overview.setTotalAlerts((long) alerts.size());
        overview.setPendingAlerts(pendingAlerts);
        overview.setProcessingAlerts(processingAlerts);
        overview.setClosedAlerts(closedAlerts);
        overview.setHighRiskPending(highRiskPending);
        overview.setTotalAssessments(assessmentMapper.selectCount(null));
        overview.setTotalCheckins(checkinMapper.selectCount(null));
        overview.setTotalFeedbacks((long) feedbacks.size());
        overview.setAverageOverallScore(roundOne(averageScore));
        overview.setCompletionRate(roundOne(alerts.isEmpty() ? 0 : closedAlerts * 100.0 / alerts.size()));

        AdminDashboardVO result = new AdminDashboardVO();
        result.setGeneratedAt(LocalDateTime.now());
        AdminDashboardVO.Range range = new AdminDashboardVO.Range();
        range.setStartDate(startDate);
        range.setEndDate(endDate);
        range.setDays(rangeDays);
        result.setRange(range);
        result.setOverview(overview);
        result.setTrend(buildTrend(startDate, rangeDays, alerts, feedbacks));
        return result;
    }

    private List<AdminDashboardVO.TrendPoint> buildTrend(LocalDate startDate, int days,
                                                         List<AlertRecord> alerts,
                                                         List<CaseFeedback> feedbacks) {
        Map<LocalDate, AdminDashboardVO.TrendPoint> points = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            AdminDashboardVO.TrendPoint point = new AdminDashboardVO.TrendPoint();
            point.setDate(startDate.plusDays(i));
            point.setNewUsers(0L);
            point.setNewAlerts(0L);
            point.setClosedAlerts(0L);
            point.setFeedbacks(0L);
            points.put(point.getDate(), point);
        }

        LocalDateTime start = startDate.atStartOfDay();
        LocalDateTime end = startDate.plusDays(days).atStartOfDay();
        List<User> users = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "user")
                .ge(User::getCreateTime, start)
                .lt(User::getCreateTime, end));
        for (User user : users) {
            AdminDashboardVO.TrendPoint point = points.get(user.getCreateTime().toLocalDate());
            if (point != null) point.setNewUsers(point.getNewUsers() + 1);
        }
        for (AlertRecord alert : alerts) {
            if (inRange(alert.getCreateTime(), start, end)) {
                AdminDashboardVO.TrendPoint point = points.get(alert.getCreateTime().toLocalDate());
                if (point != null) point.setNewAlerts(point.getNewAlerts() + 1);
            }
            if ("closed".equals(alert.getStatus()) && inRange(alert.getClosedAt(), start, end)) {
                AdminDashboardVO.TrendPoint point = points.get(alert.getClosedAt().toLocalDate());
                if (point != null) point.setClosedAlerts(point.getClosedAlerts() + 1);
            }
        }
        for (CaseFeedback feedback : feedbacks) {
            if (inRange(feedback.getLastSubmittedAt(), start, end)) {
                AdminDashboardVO.TrendPoint point = points.get(feedback.getLastSubmittedAt().toLocalDate());
                if (point != null) point.setFeedbacks(point.getFeedbacks() + 1);
            }
        }
        return new ArrayList<>(points.values());
    }

    private boolean inRange(LocalDateTime time, LocalDateTime start, LocalDateTime end) {
        return time != null && !time.isBefore(start) && time.isBefore(end);
    }

    private double roundOne(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}