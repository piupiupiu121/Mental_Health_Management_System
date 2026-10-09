package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 案例反馈多轮沟通消息。 */
@Data
@TableName("case_feedback_message")
public class CaseFeedbackMessage {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long feedbackId;
    private Long alertId;
    private Long senderId;
    private String senderRole;
    private String messageType;
    private String content;
    private Integer isRead;
    private LocalDateTime readAt;
    private LocalDateTime createTime;
}