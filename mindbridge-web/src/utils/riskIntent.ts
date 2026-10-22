export const RISK_INTENT_LABELS: Record<string, string> = {
  NONE: "无风险意图",
  SEVERE_DISTRESS: "严重痛苦",
  SUICIDAL_IDEATION: "自杀意念",
  SUICIDAL_PLAN: "自杀计划",
  SUICIDAL_ATTEMPT: "自杀尝试",
  SELF_HARM: "自伤",
  HARM_OTHERS: "伤害他人",
  ACUTE_DANGER: "急性危险",
  THIRD_PARTY_RISK: "第三方风险",
  HELP_SEEKING: "求助",
  UNKNOWN: "未知",
};

export const RISK_INTENT_OPTIONS = Object.entries(RISK_INTENT_LABELS).map(([value, label]) => ({
  value,
  label,
}));

export function riskIntentLabel(value?: string | null): string {
  if (!value) return "未识别";
  return RISK_INTENT_LABELS[value] ?? value;
}

export function riskIntentTone(value?: string | null): "danger" | "warning" | "info" | "neutral" {
  if (value === "SUICIDAL_PLAN" || value === "SUICIDAL_ATTEMPT" || value === "ACUTE_DANGER" || value === "HARM_OTHERS") {
    return "danger";
  }
  if (value === "SUICIDAL_IDEATION" || value === "SELF_HARM" || value === "SEVERE_DISTRESS") {
    return "warning";
  }
  if (value === "THIRD_PARTY_RISK" || value === "HELP_SEEKING") {
    return "info";
  }
  return "neutral";
}
