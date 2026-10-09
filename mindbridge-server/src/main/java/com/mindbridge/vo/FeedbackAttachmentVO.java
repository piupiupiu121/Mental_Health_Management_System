package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 反馈附件展示对象。 */
@Data
public class FeedbackAttachmentVO {

    private Long id;
    private String originalName;
    private String contentType;
    private Long fileSize;
    private String downloadUrl;
    private LocalDateTime createTime;
}