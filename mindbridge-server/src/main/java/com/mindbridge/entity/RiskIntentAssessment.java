package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 单条用户消息的风险意图评估记录。
 * 无论最终是否创建预警都会保留，便于复盘、误报分析和后续调参。
 */
@Data
@TableName("risk_intent_assessment")
public class RiskIntentAssessment {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long userId;
    private Long sessionId;
    private Long messageId;
    private String dialogueIntent;
    private String riskIntent;
    private String riskLevel;
    private Integer riskScore;
    private Double confidence;
    private String subject;
    private String temporality;
    private String assertion;
    private String immediacy;
    private String issueType;
    private String decision;
    private Long alertId;
    private String evidenceRedacted;
    private String reasonSummary;
    private String decisionSource;
    private Boolean shadowMode;
    private String shadowDecision;
    private String shadowRiskIntent;
    private String shadowRiskLevel;
    private Integer shadowRiskScore;
    private String shadowDecisionSource;
    private String shadowReasonSummary;
    private String modelName;
    private String promptVersion;
    private Long latencyMs;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
