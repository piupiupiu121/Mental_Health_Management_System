import { ref } from "vue";

export interface CounselorAlertPush {
  alertId: number;
  userCode: string;
  sourceType: "chat" | "emotion_checkin" | "assessment";
  sourceLabel: string;
  riskLevel: "high" | "medium" | "low";
  riskScore?: number;
  issueType?: string;
  intentCode?: string;
  intentSource?: string;
  triggerContent: string;
  createTime: string;
}

export const counselorAlertRevision = ref(0);
export const latestCounselorAlert = ref<CounselorAlertPush | null>(null);

export function markCounselorAlertReceived(payload: CounselorAlertPush) {
  latestCounselorAlert.value = payload;
  counselorAlertRevision.value += 1;
}
