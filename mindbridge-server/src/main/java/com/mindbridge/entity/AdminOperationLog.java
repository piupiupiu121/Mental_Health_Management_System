package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 管理员关键操作审计日志。 */
@Data
@TableName("admin_operation_log")
public class AdminOperationLog {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long adminId;
    private String module;
    private String action;
    private String targetType;
    private Long targetId;
    private String summary;
    private String ip;
    private String userAgent;
    private Integer success;
    private String errorMessage;
    private LocalDateTime createTime;
}