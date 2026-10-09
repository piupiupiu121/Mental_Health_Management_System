package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 用户端可评价案例。 */
@Data
public class FeedbackCaseVO {

    private Long alertId;
    private Long feedbackId;
    private Long counselorId;
    private String counselorName;
    private String riskLevel;
    private String alertStatus;
    private Boolean submitted;
    private Boolean editable;
    private Boolean locked;
    private LocalDateTime lockTime;
    private LocalDateTime closedAt;
    private LocalDateTime feedbackUpdateTime;
}