package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 案例反馈站内通知。 */
@Data
@TableName("case_feedback_notification")
public class CaseFeedbackNotification {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long feedbackId;
    private Long alertId;
    private Long recipientId;
    private String recipientRole;
    private String type;
    private String title;
    private String content;
    private Integer isRead;
    private LocalDateTime readAt;
    private LocalDateTime createTime;
}