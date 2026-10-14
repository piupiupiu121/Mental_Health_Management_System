package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 疏导师个人工作统计。 */
@Data
public class WorkStatisticsVO {

    private LocalDateTime generatedAt;
    private Range range;
    private Overview overview;
    private PeriodSummary period;
    private List<TrendPoint> trend;
    private List<DistributionItem> riskDistribution;
    private List<DistributionItem> actionDistribution;
    private FeedbackMetrics feedback;
    private List<RecentAction> recentActions;

    @Data
    public static class Range {
        private LocalDate startDate;
        private LocalDate endDate;
        private Integer days;
    }

    @Data
    public static class Overview {
        private Long totalCases;
        private Long processingCases;
        private Long closedCases;
        private Long totalActions;
        private Long totalCommunications;
        private Long pendingReturnVisits;
        private Long overdueReturnVisits;
        private Double completionRate;
        private Double averageHandlingHours;
    }

    @Data
    public static class PeriodSummary {
        private Long followUps;
        private Long returnVisits;
        private Long escalations;
        private Long closedCases;
        private Long communications;
        private Long totalWorkCount;
    }

    @Data
    public static class TrendPoint {
        private LocalDate date;
        private Long followUps;
        private Long returnVisits;
        private Long escalations;
        private Long closedCases;
        private Long communications;
    }

    @Data
    public static class DistributionItem {
        private String key;
        private String name;
        private Long value;
    }

    @Data
    public static class FeedbackMetrics {
        private Long count;
        private Double averageOverall;
        private Double averageResponseSpeed;
        private Double averageProfessionalism;
        private Double averageCommunication;
        private Double averageHelpfulness;
    }

    @Data
    public static class RecentAction {
        private Long id;
        private Long alertId;
        private String userCode;
        private String actionType;
        private String content;
        private LocalDateTime createTime;
    }
}