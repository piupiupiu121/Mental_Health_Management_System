package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 管理端首页总览。 */
@Data
public class AdminDashboardVO {

    private LocalDateTime generatedAt;
    private Range range;
    private Overview overview;
    private List<TrendPoint> trend;

    @Data
    public static class Range {
        private LocalDate startDate;
        private LocalDate endDate;
        private Integer days;
    }

    @Data
    public static class Overview {
        private Long totalUsers;
        private Long activeUsers;
        private Long totalCounselors;
        private Long activeCounselors;
        private Long totalAlerts;
        private Long pendingAlerts;
        private Long processingAlerts;
        private Long closedAlerts;
        private Long highRiskPending;
        private Long totalAssessments;
        private Long totalCheckins;
        private Long totalFeedbacks;
        private Double averageOverallScore;
        private Double completionRate;
    }

    @Data
    public static class TrendPoint {
        private LocalDate date;
        private Long newUsers;
        private Long newAlerts;
        private Long closedAlerts;
        private Long feedbacks;
    }
}