package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 案例反馈列表项。 */
@Data
public class FeedbackSummaryVO {

    private Long id;
    private Long alertId;
    private String userCode;
    private String anonymousUserLabel;
    private Long counselorId;
    private String counselorName;
    private Integer overallScore;
    private Integer responseSpeedScore;
    private Integer professionalismScore;
    private Integer communicationScore;
    private Integer helpfulnessScore;
    private String comment;
    private String status;
    private Integer version;
    private Boolean locked;
    private LocalDateTime firstSubmittedAt;
    private LocalDateTime lastSubmittedAt;
    private LocalDateTime updateTime;
}