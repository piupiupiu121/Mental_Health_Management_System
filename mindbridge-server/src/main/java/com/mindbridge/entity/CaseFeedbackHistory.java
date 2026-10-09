package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 案例反馈评分历史。 */
@Data
@TableName("case_feedback_history")
public class CaseFeedbackHistory {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long feedbackId;
    private Integer version;
    private Integer overallScore;
    private Integer responseSpeedScore;
    private Integer professionalismScore;
    private Integer communicationScore;
    private Integer helpfulnessScore;
    private String comment;
    private String changeType;
    private Long changedBy;
    private LocalDateTime createTime;
}