package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 案例反馈主表：每个预警案例保留一条当前反馈。 */
@Data
@TableName("case_feedback")
public class CaseFeedback {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long alertId;
    private Long userId;
    private Long counselorId;
    private Integer overallScore;
    private Integer responseSpeedScore;
    private Integer professionalismScore;
    private Integer communicationScore;
    private Integer helpfulnessScore;
    private String comment;
    private String status;
    private Integer version;
    private LocalDateTime firstSubmittedAt;
    private LocalDateTime lastSubmittedAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}