package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("knowledge_base")
public class KnowledgeBase {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String title;

    private String content;

    private String category;

    private String tags;

    private String source;

    @TableField("`status`")
    private String status;

    private String embeddingId;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
