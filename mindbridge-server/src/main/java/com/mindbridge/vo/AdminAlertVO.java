package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 管理端预警列表项。 */
@Data
public class AdminAlertVO {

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
    private Long followUpCount;
    private Long unreadCount;
}
