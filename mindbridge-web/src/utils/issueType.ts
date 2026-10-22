export const ISSUE_TYPE_LABELS: Record<string, string> = {
  anxiety: "焦虑",
  depression: "抑郁",
  sleep: "睡眠",
  relationship: "人际关系",
  stress: "压力",
  family: "家庭",
  academic: "学业",
  work: "工作",
  grief: "哀伤",
  crisis: "危机干预",
  other: "其他",
};

export const ISSUE_TYPE_OPTIONS = Object.entries(ISSUE_TYPE_LABELS).map(([value, label]) => ({
  value,
  label,
}));

export function issueTypeLabel(value?: string | null): string {
  if (!value) return "未分类";
  return ISSUE_TYPE_LABELS[value] ?? value;
}
