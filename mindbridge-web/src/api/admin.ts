import request from "./index";
import type { ApiResponse } from "./index";

export interface PageResult<T> {
  records: T[];
  total: number;
  page: number;
  size: number;
}

export interface AdminDashboardOverview {
  totalUsers: number;
  activeUsers: number;
  totalCounselors: number;
  activeCounselors: number;
  totalAlerts: number;
  pendingAlerts: number;
  processingAlerts: number;
  closedAlerts: number;
  highRiskPending: number;
  totalAssessments: number;
  totalCheckins: number;
  totalFeedbacks: number;
  averageOverallScore: number;
  completionRate: number;
}

export interface AdminDashboardTrendPoint {
  date: string;
  newUsers: number;
  newAlerts: number;
  closedAlerts: number;
  feedbacks: number;
}

export interface AdminDashboard {
  generatedAt: string;
  range: { startDate: string; endDate: string; days: number };
  overview: AdminDashboardOverview;
  trend: AdminDashboardTrendPoint[];
}

export interface AdminUser {
  id: number;
  username: string;
  nickname?: string;
  role: "user" | "counselor" | "admin";
  status: number;
  phone?: string;
  email?: string;
  avatar?: string;
  specialties: string[];
  lastLoginTime?: string;
  createTime: string;
  assignedAlertCount: number;
  closedAlertCount: number;
  averageFeedbackScore: number;
}

export interface AdminUserDetail extends AdminUser {
  alertCount: number;
  assessmentCount: number;
  checkinCount: number;
  conversationCount: number;
}

export interface AdminOperationLog {
  id: number;
  adminId: number;
  adminName: string;
  module: string;
  action: string;
  targetType?: string;
  targetId?: number;
  summary?: string;
  ip?: string;
  success: number;
  errorMessage?: string;
  createTime: string;
}

export interface AdminUserQuery {
  role?: string;
  status?: number;
  keyword?: string;
  page?: number;
  size?: number;
}

export function getAdminDashboard(days = 30): Promise<ApiResponse<AdminDashboard>> {
  return request.get("/api/admin/dashboard/overview", { params: { days } }).then((res) => res.data);
}

export function getAdminUsers(params: AdminUserQuery = {}): Promise<ApiResponse<PageResult<AdminUser>>> {
  return request.get("/api/admin/users", { params }).then((res) => res.data);
}

export function getAdminUserDetail(id: number): Promise<ApiResponse<AdminUserDetail>> {
  return request.get(`/api/admin/users/${id}`).then((res) => res.data);
}

export function updateAdminUser(id: number, payload: { nickname?: string; phone?: string; email?: string }): Promise<ApiResponse<void>> {
  return request.put(`/api/admin/users/${id}`, payload).then((res) => res.data);
}

export function updateAdminUserStatus(id: number, status: 0 | 1): Promise<ApiResponse<void>> {
  return request.put(`/api/admin/users/${id}/status`, { status }).then((res) => res.data);
}

export function resetAdminUserPassword(id: number): Promise<ApiResponse<{ password: string }>> {
  return request.post(`/api/admin/users/${id}/reset-password`).then((res) => res.data);
}

export function getAdminCounselors(params: Omit<AdminUserQuery, "role"> = {}): Promise<ApiResponse<PageResult<AdminUser>>> {
  return request.get("/api/admin/counselors", { params }).then((res) => res.data);
}

export function createAdminCounselor(payload: { username: string; password: string; nickname?: string; phone?: string; email?: string; specialties: string[] }): Promise<ApiResponse<number>> {
  return request.post("/api/admin/counselors", {
    ...payload,
    specialties: payload.specialties.join(","),
  }).then((res) => res.data);
}

export function updateAdminCounselor(id: number, payload: { nickname?: string; phone?: string; email?: string; specialties?: string[] }): Promise<ApiResponse<void>> {
  return request.put(`/api/admin/counselors/${id}`, {
    ...payload,
    specialties: payload.specialties?.join(","),
  }).then((res) => res.data);
}

export function updateAdminCounselorStatus(id: number, status: 0 | 1): Promise<ApiResponse<void>> {
  return request.put(`/api/admin/counselors/${id}/status`, { status }).then((res) => res.data);
}

export function resetAdminCounselorPassword(id: number): Promise<ApiResponse<{ password: string }>> {
  return request.post(`/api/admin/counselors/${id}/reset-password`).then((res) => res.data);
}

export function getAdminOperationLogs(params: { module?: string; action?: string; adminId?: number; startDate?: string; endDate?: string; page?: number; size?: number } = {}): Promise<ApiResponse<PageResult<AdminOperationLog>>> {
  return request.get("/api/admin/logs", { params }).then((res) => res.data);
}
export interface AdminAlertStats {
  total: number;
  pending: number;
  processing: number;
  closed: number;
  ignored: number;
  highRiskPending: number;
}

export interface AlertQualityDistributionItem {
  key: string;
  count: number;
}

export interface AdminAlertQualityStats {
  totalAlerts: number;
  totalFeedback: number;
  confirmed: number;
  falsePositive: number;
  feedbackCoverage: number;
  confirmedRate: number;
  falsePositiveRate: number;
  correctedIntentCount: number;
  correctedRiskLevelCount: number;
  shadowAssessmentCount: number;
  shadowAlertSuggestedCount: number;
  shadowAlertRate: number;
  shadowOnlySuggestedCount: number;
  correctedIntentDistribution: AlertQualityDistributionItem[];
  correctedRiskLevelDistribution: AlertQualityDistributionItem[];
}

export interface AdminShadowAssessment {
  id: number;
  userCode: string;
  sessionId?: number;
  messageId?: number;
  alertId?: number;
  dialogueIntent?: string;
  riskIntent?: string;
  riskLevel?: string;
  riskScore?: number;
  confidence?: number;
  issueType?: string;
  subject?: string;
  temporality?: string;
  assertion?: string;
  immediacy?: string;
  decision?: string;
  decisionSource?: string;
  shadowDecision?: string;
  shadowRiskIntent?: string;
  shadowRiskLevel?: string;
  shadowRiskScore?: number;
  shadowDecisionSource?: string;
  correctedIntent?: string;
  correctedRiskLevel?: string;
  intentMatched?: boolean;
  riskLevelMatched?: boolean;
  evidenceRedacted?: string;
  shadowReasonSummary?: string;
  modelName?: string;
  promptVersion?: string;
  latencyMs?: number;
  createTime: string;
}

export interface AdminShadowModelBreakdown {
  modelName?: string;
  promptVersion?: string;
  total: number;
  shadowAlertSuggested: number;
  shadowOnlySuggested: number;
  correctedSamples: number;
  intentMatchedCount: number;
  intentMatchRate: number;
}

export interface AdminShadowIntentBreakdown {
  riskIntent?: string;
  total: number;
  shadowAlertSuggested: number;
  shadowOnlySuggested: number;
  correctedSamples: number;
  intentMatchedCount: number;
  intentMatchRate: number;
}

export interface AdminShadowEvaluation {
  totalAssessments: number;
  shadowAlertSuggested: number;
  shadowOnlySuggested: number;
  shadowAlertRate: number;
  correctedSamples: number;
  intentMatchedCount: number;
  riskLevelCorrectedSamples: number;
  riskLevelMatchedCount: number;
  intentMatchRate: number;
  riskLevelMatchRate: number;
  modelBreakdown: AdminShadowModelBreakdown[];
  intentBreakdown: AdminShadowIntentBreakdown[];
  page: PageResult<AdminShadowAssessment>;
}

export interface AdminAlert {
  id: number;
  userCode: string;
  riskLevel: "high" | "medium" | "low";
  issueType?: string;
  issueConfidence?: number;
  classificationSource?: string;
  intentCode?: string;
  intentConfidence?: number;
  intentSource?: string;
  status: "pending" | "processing" | "closed" | "ignored";
  triggerContent?: string;
  riskKeywords?: string;
  judgeBasis?: string;
  counselorId?: number;
  counselorName?: string;
  createTime: string;
  handledAt?: string;
  closedAt?: string;
  followUpCount: number;
  unreadCount: number;
}

export interface AdminAlertTimelineItem {
  id: number;
  type: string;
  title: string;
  content?: string;
  operatorName: string;
  createTime: string;
}

export interface AdminAlertDetail extends AdminAlert {
  communicationCount: number;
  timeline: AdminAlertTimelineItem[];
}

export interface AdminAlertQuery {
  riskLevel?: string;
  status?: string;
  counselorId?: number;
  keyword?: string;
  startDate?: string;
  endDate?: string;
  page?: number;
  size?: number;
}

export function getAdminAlertStats(): Promise<ApiResponse<AdminAlertStats>> {
  return request.get("/api/admin/alerts/stats").then((res) => res.data);
}

export function getAdminAlertQualityStats(days = 30): Promise<ApiResponse<AdminAlertQualityStats>> {
  return request.get("/api/admin/alerts/quality-stats", { params: { days } }).then((res) => res.data);
}

export function getAdminShadowEvaluation(params: {
  days?: number;
  riskIntent?: string;
  modelName?: string;
  promptVersion?: string;
  page?: number;
  size?: number;
} = {}): Promise<ApiResponse<AdminShadowEvaluation>> {
  return request.get("/api/admin/alerts/shadow-evaluation", { params }).then((res) => res.data);
}

export function getAdminAlerts(params: AdminAlertQuery = {}): Promise<ApiResponse<PageResult<AdminAlert>>> {
  return request.get("/api/admin/alerts", { params }).then((res) => res.data);
}

export function getAdminAlertDetail(id: number): Promise<ApiResponse<AdminAlertDetail>> {
  return request.get(`/api/admin/alerts/${id}`).then((res) => res.data);
}

export function assignAdminAlert(id: number, counselorId: number, reason?: string): Promise<ApiResponse<void>> {
  return request.post(`/api/admin/alerts/${id}/assign`, { counselorId, reason }).then((res) => res.data);
}

export function closeAdminAlert(id: number, reason: string): Promise<ApiResponse<void>> {
  return request.post(`/api/admin/alerts/${id}/close`, { reason }).then((res) => res.data);
}

export function ignoreAdminAlert(id: number, reason: string): Promise<ApiResponse<void>> {
  return request.post(`/api/admin/alerts/${id}/ignore`, { reason }).then((res) => res.data);
}
export interface AdminAssessmentQuestion {
  id: number;
  scaleType: string;
  questionNo: number;
  questionText: string;
  options: Array<{ text: string; value: number }>;
  dimension?: string;
  status: number;
  createTime: string;
}

export interface AdminKnowledge {
  id: number;
  title: string;
  content: string;
  category?: string;
  tags?: string;
  source?: string;
  status: "active" | "inactive" | "pending_sync";
  embeddingId?: string;
  version: number;
  synced: boolean;
  createTime: string;
  updateTime: string;
}

export interface AdminKnowledgeSyncResult {
  total: number;
  success: number;
  failed: number;
  errors: string[];
}

export function getAdminAssessmentQuestions(params: { scaleType?: string; status?: number; keyword?: string; page?: number; size?: number } = {}): Promise<ApiResponse<PageResult<AdminAssessmentQuestion>>> {
  return request.get("/api/admin/assessment-questions", { params }).then((res) => res.data);
}

export function createAdminAssessmentQuestion(payload: { scaleType: string; questionNo: number; questionText: string; options: Array<{ text: string; value: number }>; dimension?: string; status?: number }): Promise<ApiResponse<number>> {
  return request.post("/api/admin/assessment-questions", payload).then((res) => res.data);
}

export function updateAdminAssessmentQuestion(id: number, payload: { scaleType: string; questionNo: number; questionText: string; options: Array<{ text: string; value: number }>; dimension?: string; status?: number }): Promise<ApiResponse<void>> {
  return request.put(`/api/admin/assessment-questions/${id}`, payload).then((res) => res.data);
}

export function updateAdminAssessmentQuestionStatus(id: number, status: 0 | 1): Promise<ApiResponse<void>> {
  return request.put(`/api/admin/assessment-questions/${id}/status`, { status }).then((res) => res.data);
}

export function getAdminKnowledge(params: { category?: string; status?: string; keyword?: string; page?: number; size?: number } = {}): Promise<ApiResponse<PageResult<AdminKnowledge>>> {
  return request.get("/api/admin/knowledge", { params }).then((res) => res.data);
}

export function createAdminKnowledge(payload: { title: string; content: string; category?: string; tags?: string; source?: string }): Promise<ApiResponse<number>> {
  return request.post("/api/admin/knowledge", payload).then((res) => res.data);
}

export function updateAdminKnowledge(id: number, payload: { title: string; content: string; category?: string; tags?: string; source?: string }): Promise<ApiResponse<void>> {
  return request.put(`/api/admin/knowledge/${id}`, payload).then((res) => res.data);
}

export function updateAdminKnowledgeStatus(id: number, status: "active" | "inactive" | "pending_sync"): Promise<ApiResponse<void>> {
  return request.put(`/api/admin/knowledge/${id}/status`, { status }).then((res) => res.data);
}

export function syncAdminKnowledge(id: number): Promise<ApiResponse<string>> {
  return request.post(`/api/admin/knowledge/${id}/sync`).then((res) => res.data);
}

export function syncAllAdminKnowledge(): Promise<ApiResponse<AdminKnowledgeSyncResult>> {
  return request.post("/api/admin/knowledge/sync-all").then((res) => res.data);
}
export interface AdminSystemConfig {
  id: number;
  configKey: string;
  configValue: string;
  description?: string;
  updateTime: string;
}

export function getAdminSystemConfigs(): Promise<ApiResponse<AdminSystemConfig[]>> {
  return request.get("/api/admin/system-config").then((res) => res.data);
}

export function updateAdminSystemConfigs(values: Record<string, string>): Promise<ApiResponse<void>> {
  return request.put("/api/admin/system-config", values).then((res) => res.data);
}

export function getAdminReportSummary(days = 30): Promise<ApiResponse<AdminDashboard>> {
  return request.get("/api/admin/reports/summary", { params: { days } }).then((res) => res.data);
}

export async function downloadAdminReport(type: "users" | "alerts" | "feedback" | "workload", days = 30): Promise<void> {
  const token = localStorage.getItem("token");
  const baseUrl = (import.meta.env.VITE_API_BASE_URL as string | undefined) || "";
  const response = await fetch(`${baseUrl}/api/admin/reports/export/${type}?days=${days}`, {
    headers: { Authorization: `Bearer ${token || ""}` },
  });
  if (!response.ok) throw new Error("报表导出失败");
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = `${type}-report-${days}d.csv`;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}
