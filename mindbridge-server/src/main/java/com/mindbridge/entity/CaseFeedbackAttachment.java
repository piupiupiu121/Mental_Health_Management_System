package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 案例反馈附件。 */
@Data
@TableName("case_feedback_attachment")
public class CaseFeedbackAttachment {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long feedbackId;
    private Long historyId;
    private Long messageId;
    private Long uploaderId;
    private String originalName;
    private String storedName;
    private String storagePath;
    private String contentType;
    private Long fileSize;
    private String sha256;
    private LocalDateTime createTime;
}