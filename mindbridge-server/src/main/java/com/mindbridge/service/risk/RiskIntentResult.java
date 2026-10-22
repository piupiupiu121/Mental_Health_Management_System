package com.mindbridge.service.risk;

import java.util.List;

/**
 * 大模型返回的结构化风险意图结果。
 */
public record RiskIntentResult(
        boolean available,
        boolean hasRisk,
        String riskLevel,
        String issueType,
        double confidence,
        RiskIntentType riskIntent,
        DialogueIntentType dialogueIntent,
        String subject,
        String temporality,
        String assertion,
        String immediacy,
        boolean needsHumanReview,
        List<String> evidence,
        String reason
) {
    public RiskIntentResult {
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
    }

    public static RiskIntentResult unavailable() {
        return new RiskIntentResult(false, false, "none", null, 0,
                RiskIntentType.UNKNOWN, DialogueIntentType.UNKNOWN,
                "unknown", "unknown", "unknown", "none",
                true, List.of(), null);
    }

    public static RiskIntentResult none(DialogueIntentType dialogueIntent, String reason) {
        return new RiskIntentResult(true, false, "none", null, 0,
                RiskIntentType.NONE, dialogueIntent,
                "self", "current", "asserted", "none",
                false, List.of(), reason);
    }

    public String safeSubject() {
        return subject == null ? "unknown" : subject.toLowerCase();
    }

    public String safeTemporality() {
        return temporality == null ? "unknown" : temporality.toLowerCase();
    }

    public String safeAssertion() {
        return assertion == null ? "unknown" : assertion.toLowerCase();
    }

    public String safeImmediacy() {
        return immediacy == null ? "none" : immediacy.toLowerCase();
    }
}
