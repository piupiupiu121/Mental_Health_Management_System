package com.mindbridge.vo;

import lombok.Data;

import java.util.List;

/** 情绪打卡风险判断结果。 */
@Data
public class EmotionRiskAssessmentVO {

    private boolean alertTriggered;
    private String riskLevel;
    private Integer riskScore;
    private List<String> reasons;
    private List<String> riskKeywords;
    private Long alertId;
    private boolean alertCreated;
    private String userMessage;
}
