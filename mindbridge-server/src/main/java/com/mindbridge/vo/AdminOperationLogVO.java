package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 管理员操作日志展示对象。 */
@Data
public class AdminOperationLogVO {

    private Long id;
    private Long adminId;
    private String adminName;
    private String module;
    private String action;
    private String targetType;
    private Long targetId;
    private String summary;
    private String ip;
    private Integer success;
    private String errorMessage;
    private LocalDateTime createTime;
}