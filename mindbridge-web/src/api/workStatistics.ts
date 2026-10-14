import request from "./index";
import type { ApiResponse } from "./index";

export interface WorkStatisticsRange {
  startDate: string;
  endDate: string;
  days: number;
}

export interface WorkStatisticsOverview {
  totalCases: number;
  processingCases: number;
  closedCases: number;
  totalActions: number;
  totalCommunications: number;
  pendingReturnVisits: number;
  overdueReturnVisits: number;
  completionRate: number;
  averageHandlingHours: number;
}

export interface WorkStatisticsPeriod {
  followUps: number;
  returnVisits: number;
  escalations: number;
  closedCases: number;
  communications: number;
  totalWorkCount: number;
}

export interface WorkStatisticsTrendPoint {
  date: string;
  followUps: number;
  returnVisits: number;
  escalations: number;
  closedCases: number;
  communications: number;
}

export interface WorkStatisticsDistributionItem {
  key: string;
  name: string;
  value: number;
}

export interface WorkStatisticsFeedback {
  count: number;
  averageOverall: number;
  averageResponseSpeed: number;
  averageProfessionalism: number;
  averageCommunication: number;
  averageHelpfulness: number;
}

export interface WorkStatisticsRecentAction {
  id: number;
  alertId: number;
  userCode?: string;
  actionType: "FOLLOW_UP" | "RETURN_VISIT" | "ESCALATION" | "CLOSE";
  content?: string;
  createTime: string;
}

export interface WorkStatistics {
  generatedAt: string;
  range: WorkStatisticsRange;
  overview: WorkStatisticsOverview;
  period: WorkStatisticsPeriod;
  trend: WorkStatisticsTrendPoint[];
  riskDistribution: WorkStatisticsDistributionItem[];
  actionDistribution: WorkStatisticsDistributionItem[];
  feedback: WorkStatisticsFeedback;
  recentActions: WorkStatisticsRecentAction[];
}

export function getWorkStatistics(days = 30): Promise<ApiResponse<WorkStatistics>> {
  return request.get("/api/work-statistics", { params: { days } }).then((res) => res.data);
}