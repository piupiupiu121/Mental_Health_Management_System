import request from "./index";
import type { ApiResponse } from "./index";

/** 我的跟进案例 */
export interface FollowUpCase {
  alertId: number;
  userCode: string;
  riskLevel: "high" | "medium" | "low";
  status: "processing" | "closed";
  triggerContent?: string;
  riskKeywords?: string;
  createTime?: string;
  handledAt?: string;
  closedAt?: string;
  lastActionType?: string;
  lastFollowUpContent?: string;
  lastFollowUpTime?: string;
  nextRemindAt?: string;
  remindDue?: boolean;
  unreadUserMessages?: number;
}

/** 跟进记录 */
export interface FollowUpRecord {
  id: number;
  alertId: number;
  counselorName?: string;
  actionType: "FOLLOW_UP" | "RETURN_VISIT" | "ESCALATION" | "CLOSE";
  content?: string;
  referralResource?: string;
  nextCallbackTime?: string;
  createTime?: string;
}

/** 获取我的跟进案例列表 */
export function getMyCases(): Promise<ApiResponse<FollowUpCase[]>> {
  return request.get("/api/followup/cases").then((res) => res.data);
}

/** 获取案例跟进记录时间线 */
export function getFollowUpRecords(alertId: number): Promise<ApiResponse<FollowUpRecord[]>> {
  return request.get(`/api/followup/${alertId}/records`).then((res) => res.data);
}

/** 填写跟进记录（remindAt 可选：安排回访时间） */
export function addFollowUp(
  alertId: number,
  payload: { content: string; remindAt?: string }
): Promise<ApiResponse<FollowUpRecord>> {
  return request.post(`/api/followup/${alertId}/follow-up`, payload).then((res) => res.data);
}

/** 完成回访 */
export function completeReturnVisit(
  alertId: number,
  payload: { content: string }
): Promise<ApiResponse<FollowUpRecord>> {
  return request.post(`/api/followup/${alertId}/return-visit`, payload).then((res) => res.data);
}

/** 转介升级 */
export function escalateAlert(
  alertId: number,
  payload: { escalationType: "HOSPITAL" | "HOTLINE"; resource: string; reason: string }
): Promise<ApiResponse<FollowUpRecord>> {
  return request.post(`/api/followup/${alertId}/escalate`, payload).then((res) => res.data);
}

/** 结案 */
export function closeCase(
  alertId: number,
  payload: { content: string }
): Promise<ApiResponse<FollowUpRecord>> {
  return request.post(`/api/followup/${alertId}/close`, payload).then((res) => res.data);
}
