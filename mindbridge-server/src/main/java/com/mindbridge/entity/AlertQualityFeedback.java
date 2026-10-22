package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 疏导师对预警质量的反馈。 */
@Data
@TableName("alert_quality_feedback")
public class AlertQualityFeedback {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long alertId;
    private Long counselorId;
    private String feedbackType;
    private String correctedIntent;
    private String correctedRiskLevel;
    private String reason;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
