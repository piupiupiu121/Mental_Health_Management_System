package com.mindbridge.service.risk;

/** 规则、模型和上下文融合后的最终预警决策。 */
public record RiskDecision(
        boolean alertRequired,
        String riskLevel,
        int riskScore,
        RiskIntentType riskIntent,
        String decisionSource,
        boolean needsHumanReview,
        String reasoning
) {
    public static RiskDecision ignore(String reasoning) {
        return new RiskDecision(false, "none", 0, RiskIntentType.NONE,
                "rule", false, reasoning);
    }

    public String assessmentDecision() {
        if (alertRequired) {
            return "alert";
        }
        if (riskIntent != null && riskIntent != RiskIntentType.NONE
                && riskIntent != RiskIntentType.UNKNOWN) {
            return "watch";
        }
        return "ignore";
    }
}
