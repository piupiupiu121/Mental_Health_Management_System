package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 管理端影子评估样本。 */
@Data
public class ShadowAssessmentVO {
    private Long id;
    private String userCode;
    private Long sessionId;
    private Long messageId;
    private Long alertId;
    private String dialogueIntent;
    private String riskIntent;
    private String riskLevel;
    private Integer riskScore;
    private Double confidence;
    private String issueType;
    private String subject;
    private String temporality;
    private String assertion;
    private String immediacy;
    private String decision;
    private String decisionSource;
    private String shadowDecision;
    private String shadowRiskIntent;
    private String shadowRiskLevel;
    private Integer shadowRiskScore;
    private String shadowDecisionSource;
    private String correctedIntent;
    private String correctedRiskLevel;
    private Boolean intentMatched;
    private Boolean riskLevelMatched;
    private String evidenceRedacted;
    private String shadowReasonSummary;
    private String modelName;
    private String promptVersion;
    private Long latencyMs;
    private LocalDateTime createTime;
}
