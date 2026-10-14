package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 管理端知识库展示对象。 */
@Data
public class AdminKnowledgeVO {
    private Long id;
    private String title;
    private String content;
    private String category;
    private String tags;
    private String source;
    private String status;
    private String embeddingId;
    private Integer version;
    private Boolean synced;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}