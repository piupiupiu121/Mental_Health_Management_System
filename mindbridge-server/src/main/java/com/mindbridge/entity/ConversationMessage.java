package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("conversation_message")
public class ConversationMessage {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    private Long userId;

    private String role;

    private String content;

    private String emotionLabel;

    @TableField("is_alert_trigger")
    private Boolean isAlertTrigger;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}

