package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 案例反馈详情。 */
@Data
public class FeedbackDetailVO {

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
    private Boolean editable;
    private Boolean locked;
    private LocalDateTime lockTime;
    private LocalDateTime firstSubmittedAt;
    private LocalDateTime lastSubmittedAt;
    private String alertStatus;
    private LocalDateTime alertClosedAt;
    private List<FeedbackHistoryVO> history;
    private List<FeedbackMessageVO> messages;
}