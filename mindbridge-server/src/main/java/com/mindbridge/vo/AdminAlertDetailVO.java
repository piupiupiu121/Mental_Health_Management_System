package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 管理端预警详情。 */
@Data
public class AdminAlertDetailVO {

    private Long id;
    private String userCode;
    private String riskLevel;
    private String issueType;
    private Double issueConfidence;
    private String classificationSource;
    private String intentCode;
    private Double intentConfidence;
    private String intentSource;
    private String status;
    private String triggerContent;
    private String riskKeywords;
    private String judgeBasis;
    private Long counselorId;
    private String counselorName;
    private LocalDateTime createTime;
    private LocalDateTime handledAt;
    private LocalDateTime closedAt;
    private Long communicationCount;
    private Long unreadCount;
    private List<TimelineItem> timeline;

    @Data
    public static class TimelineItem {
        private Long id;
        private String type;
        private String title;
        private String content;
        private String operatorName;
        private LocalDateTime createTime;
    }
}
