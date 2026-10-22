package com.mindbridge.service.risk;

import java.util.Locale;

/**
 * 风险意图：表示用户当前表达的危险性质，不等同于问题领域或风险等级。
 */
public enum RiskIntentType {
    NONE("无风险意图"),
    SEVERE_DISTRESS("严重痛苦"),
    SUICIDAL_IDEATION("自杀意念"),
    SUICIDAL_PLAN("自杀计划"),
    SUICIDAL_ATTEMPT("自杀尝试"),
    SELF_HARM("自伤"),
    HARM_OTHERS("伤害他人"),
    ACUTE_DANGER("急性危险"),
    THIRD_PARTY_RISK("第三方风险"),
    HELP_SEEKING("求助"),
    UNKNOWN("未知");

    private final String label;

    RiskIntentType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean isHighPriority() {
        return this == SUICIDAL_PLAN || this == SUICIDAL_ATTEMPT
                || this == HARM_OTHERS || this == ACUTE_DANGER;
    }

    public static RiskIntentType normalize(String value) {
        if (value == null || value.isBlank()) {
            return UNKNOWN;
        }
        String candidate = value.trim().toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
        try {
            return valueOf(candidate);
        } catch (IllegalArgumentException ignored) {
            return UNKNOWN;
        }
    }

    /**
     * 兼容旧版模型只返回 has_risk / risk_level / issue_type 的情况。
     */
    public static RiskIntentType fromLegacy(String riskLevel, String issueType) {
        if ("high".equalsIgnoreCase(riskLevel)) {
            return "crisis".equalsIgnoreCase(issueType)
                    ? SUICIDAL_IDEATION : HARM_OTHERS;
        }
        if ("medium".equalsIgnoreCase(riskLevel) || "low".equalsIgnoreCase(riskLevel)) {
            return SEVERE_DISTRESS;
        }
        return NONE;
    }
}
