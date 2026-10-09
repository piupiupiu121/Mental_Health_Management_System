import request from "./index";
import type { ApiResponse } from "./index";

export type FeedbackStatus = "pending" | "read" | "replied" | "processed";

export interface FeedbackAttachment {
  id: number;
  originalName: string;
  contentType?: string;
  fileSize: number;
  downloadUrl: string;
  createTime: string;
}

export interface FeedbackHistory {
  id: number;
  version: number;
  overallScore: number;
  responseSpeedScore: number;
  professionalismScore: number;
  communicationScore: number;
  helpfulnessScore: number;
  comment?: string;
  changeType: "CREATE" | "UPDATE";
  createTime: string;
  attachments: FeedbackAttachment[];
}

export interface FeedbackMessage {
  id: number;
  senderRole: "user" | "counselor" | "admin" | "system";
  senderName: string;
  messageType: "normal" | "system";
  content: string;
  createTime: string;
  attachments: FeedbackAttachment[];
}

export interface FeedbackDetail {
  id?: number;
  alertId: number;
  userCode?: string;
  anonymousUserLabel?: string;
  counselorId?: number;
  counselorName?: string;
  overallScore?: number;
  responseSpeedScore?: number;
  professionalismScore?: number;
  communicationScore?: number;
  helpfulnessScore?: number;
  comment?: string;
  status?: FeedbackStatus;
  version?: number;
  editable: boolean;
  locked: boolean;
  lockTime?: string;
  firstSubmittedAt?: string;
  lastSubmittedAt?: string;
  alertStatus: string;
  alertClosedAt?: string;
  history: FeedbackHistory[];
  messages: FeedbackMessage[];
}

export interface FeedbackCase {
  alertId: number;
  feedbackId?: number;
  counselorId?: number;
  counselorName?: string;
  riskLevel: "high" | "medium" | "low";
  alertStatus: string;
  submitted: boolean;
  editable: boolean;
  locked: boolean;
  lockTime?: string;
  closedAt?: string;
  feedbackUpdateTime?: string;
}

export interface FeedbackSummary {
  id: number;
  alertId: number;
  userCode?: string;
  anonymousUserLabel?: string;
  counselorId?: number;
  counselorName?: string;
  overallScore: number;
  responseSpeedScore: number;
  professionalismScore: number;
  communicationScore: number;
  helpfulnessScore: number;
  comment?: string;
  status: FeedbackStatus;
  version: number;
  locked: boolean;
  firstSubmittedAt: string;
  lastSubmittedAt: string;
  updateTime: string;
}

export interface FeedbackStats {
  total: number;
  pending: number;
  read: number;
  replied: number;
  processed: number;
  averageOverallScore: number;
}

export interface FeedbackNotification {
  id: number;
  feedbackId?: number;
  alertId?: number;
  type: string;
  title: string;
  content?: string;
  isRead: boolean;
  createTime: string;
}

export interface FeedbackSubmitPayload {
  overallScore: number;
  responseSpeedScore: number;
  professionalismScore: number;
  communicationScore: number;
  helpfulnessScore: number;
  comment?: string;
}

export interface CounselorOption {
  id: number;
  username: string;
  nickname: string;
}

function buildFormData(payload: object | null, files: File[]): FormData {
  const formData = new FormData();
  if (payload) {
    Object.entries(payload).forEach(([key, value]) => {
      if (value !== undefined && value !== null) formData.append(key, String(value));
    });
  }
  files.forEach((file) => formData.append("files", file));
  return formData;
}

export function getMyFeedbackCases(): Promise<ApiResponse<FeedbackCase[]>> {
  return request.get("/api/case-feedback/user/cases").then((res) => res.data);
}

export function getMyFeedbackCase(alertId: number): Promise<ApiResponse<FeedbackDetail>> {
  return request.get(`/api/case-feedback/alert/${alertId}`).then((res) => res.data);
}

export function submitFeedback(
  alertId: number,
  payload: FeedbackSubmitPayload,
  files: File[] = []
): Promise<ApiResponse<FeedbackDetail>> {
  return request
    .post(`/api/case-feedback/alert/${alertId}/submit`, buildFormData(payload, files), {
      headers: { "Content-Type": "multipart/form-data" },
    })
    .then((res) => res.data);
}

export function getFeedbackDetail(feedbackId: number): Promise<ApiResponse<FeedbackDetail>> {
  return request.get(`/api/case-feedback/${feedbackId}`).then((res) => res.data);
}

export function replyFeedback(
  feedbackId: number,
  content: string,
  files: File[] = []
): Promise<ApiResponse<FeedbackDetail>> {
  return request
    .post(`/api/case-feedback/${feedbackId}/messages`, buildFormData({ content }, files), {
      headers: { "Content-Type": "multipart/form-data" },
    })
    .then((res) => res.data);
}

export function listStaffFeedbacks(params: Record<string, unknown> = {}): Promise<ApiResponse<FeedbackSummary[]>> {
  return request.get("/api/case-feedback/list", { params }).then((res) => res.data);
}

export function getFeedbackStats(): Promise<ApiResponse<FeedbackStats>> {
  return request.get("/api/case-feedback/stats").then((res) => res.data);
}

export function markFeedbackRead(feedbackId: number): Promise<ApiResponse<void>> {
  return request.post(`/api/case-feedback/${feedbackId}/read`).then((res) => res.data);
}

export function markFeedbackProcessed(feedbackId: number): Promise<ApiResponse<void>> {
  return request.post(`/api/case-feedback/${feedbackId}/process`).then((res) => res.data);
}

export function transferFeedback(feedbackId: number, targetCounselorId: number, reason?: string): Promise<ApiResponse<void>> {
  return request
    .post(`/api/case-feedback/${feedbackId}/transfer`, { targetCounselorId, reason })
    .then((res) => res.data);
}

export function getCounselorOptions(): Promise<ApiResponse<CounselorOption[]>> {
  return request.get("/api/case-feedback/counselors").then((res) => res.data);
}

export function getFeedbackNotifications(limit = 30): Promise<ApiResponse<FeedbackNotification[]>> {
  return request.get("/api/case-feedback/notifications/list", { params: { limit } }).then((res) => res.data);
}

export function getFeedbackUnreadCount(): Promise<ApiResponse<{ count: number }>> {
  return request.get("/api/case-feedback/notifications/unread-count").then((res) => res.data);
}

export function readFeedbackNotification(id: number): Promise<ApiResponse<void>> {
  return request.put(`/api/case-feedback/notifications/${id}/read`).then((res) => res.data);
}

export async function downloadFeedbackAttachment(attachment: FeedbackAttachment): Promise<void> {
  const token = localStorage.getItem("token");
  const baseUrl = (import.meta.env.VITE_API_BASE_URL as string | undefined) || "";
  const response = await fetch(baseUrl + attachment.downloadUrl, {
    headers: { Authorization: `Bearer ${token || ""}` },
  });
  if (!response.ok) {
    throw new Error("附件下载失败");
  }
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = attachment.originalName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}