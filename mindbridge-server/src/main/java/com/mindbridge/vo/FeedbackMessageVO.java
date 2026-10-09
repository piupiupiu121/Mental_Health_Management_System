package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 反馈讨论消息。 */
@Data
public class FeedbackMessageVO {

    private Long id;
    private String senderRole;
    private String senderName;
    private String messageType;
    private String content;
    private LocalDateTime createTime;
    private List<FeedbackAttachmentVO> attachments;
}