package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 案例反馈站内通知。 */
@Data
public class FeedbackNotificationVO {

    private Long id;
    private Long feedbackId;
    private Long alertId;
    private String type;
    private String title;
    private String content;
    private Boolean isRead;
    private LocalDateTime createTime;
}