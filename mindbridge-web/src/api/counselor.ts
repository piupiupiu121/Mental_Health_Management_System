import request from "./index";
import type { ApiResponse } from "./index";

/** 预警列表项（脱敏） */
export interface AlertItem {
  id: number;
  userCode: string;
  sourceType: "chat" | "emotion_checkin" | "assessment";
  sourceLabel: string;
  riskLevel: "high" | "medium" | "low";
  riskScore?: number;
  issueType?: string;
  issueConfidence?: number;
  classificationSource?: string;
  intentCode?: string;
  intentConfidence?: number;
  intentSource?: string;
  status: "pending" | "processing" | "closed" | "ignored";
  triggerContent: string;
  riskKeywords: string;
  judgeBasis: string;
  counselorName?: string;
  publicPool?: boolean;
  createTime: string;
  handledAt?: string;
}

/** 预警工作台统计卡片 */
export interface AlertStats {
  pending: number;
  highRisk: number;
  todayNew: number;
  closed: number;
  processing: number;
}

/** 预警列表查询参数 */
export interface AlertListParams {
  status?: string;
  riskLevel?: string;
  keyword?: string;
}

/** 获取预警列表 */
export function getAlertList(params: AlertListParams = {}): Promise<ApiResponse<AlertItem[]>> {
  return request.get("/api/alert/list", { params }).then((res) => res.data);
}

/** 获取预警统计卡片 */
export function getAlertStats(): Promise<ApiResponse<AlertStats>> {
  return request.get("/api/alert/stats").then((res) => res.data);
}

/** 接警：认领预警到当前疏导师名下 */
export function claimAlert(id: number): Promise<ApiResponse<AlertItem>> {
  return request.post(`/api/alert/${id}/claim`).then((res) => res.data);
}

/** 脱敏会话消息 */
export interface AlertMessage {
  id: number;
  role: "user" | "assistant";
  content: string;
  isAlertTrigger: boolean;
  createTime: string;
}

export interface EmotionTrendPoint {
  date: string;
  emotionType: string;
  intensity: number;
}

/** 情绪打卡预警上下文 */
export interface AlertEmotionContext {
  checkinId: number;
  checkinDate: string;
  emotionType: string;
  intensity: number;
  tags?: string | null;
  diaryText?: string | null;
  riskScore?: number;
  riskReasons: string[];
  checkinTime: string;
  trend: EmotionTrendPoint[];
}

/** 脱敏会话详情 */
export interface AlertSessionDetail {
  alertId: number;
  userCode: string;
  sourceType: "chat" | "emotion_checkin" | "assessment";
  sourceLabel: string;
  riskLevel: "high" | "medium" | "low";
  riskScore?: number;
  issueType?: string;
  issueConfidence?: number;
  classificationSource?: string;
  intentCode?: string;
  intentConfidence?: number;
  intentSource?: string;
  status: "pending" | "processing" | "closed" | "ignored";
  triggerContent: string;
  riskKeywords: string;
  judgeBasis: string;
  counselorName?: string;
  createTime: string;
  qualityFeedbackType?: string | null;
  qualityFeedbackReason?: string | null;
  qualityCorrectedIntent?: string | null;
  qualityCorrectedRiskLevel?: string | null;
  emotionContext?: AlertEmotionContext | null;
  sessionId?: number;
  sessionTitle?: string;
  sessionStartTime?: string;
  messages: AlertMessage[];
}

export interface AlertQualityFeedbackPayload {
  feedbackType: "false_positive" | "confirmed";
  correctedIntent?: string;
  correctedRiskLevel?: "high" | "medium" | "low" | "none";
  reason?: string;
}

export interface CounselorTransferTarget {
  id: number;
  username: string;
  nickname: string;
  specialties: string[];
  activeAlertCount: number;
}

export function getCounselorTransferTargets(): Promise<ApiResponse<CounselorTransferTarget[]>> {
  return request.get("/api/alert/transfer-targets").then((res) => res.data);
}

export function transferAlertToCounselor(
  alertId: number,
  targetCounselorId: number,
  reason: string,
): Promise<ApiResponse<void>> {
  return request.post(`/api/alert/${alertId}/transfer`, {
    targetCounselorId,
    reason,
  }).then((res) => res.data);
}

/** 提交预警质量反馈 */
export function submitAlertQualityFeedback(alertId: number, payload: AlertQualityFeedbackPayload): Promise<ApiResponse<void>> {
  return request.post(`/api/alert/${alertId}/quality-feedback`, payload).then((res) => res.data);
}

/** 获取脱敏会话详情 */
export function getAlertSession(alertId: number): Promise<ApiResponse<AlertSessionDetail>> {
  return request.get(`/api/alert/${alertId}/session`).then((res) => res.data);
}
