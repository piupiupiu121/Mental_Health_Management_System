import request from "@/api/index";
import type { ApiResponse } from "@/api/index";

/** 时间轴条目 */
export interface TimelineItem {
  type: "emotion_checkin" | "assessment" | "chat_session";
  date: string;
  time: string;
  title: string;
  summary: string;
  tags: string[];
  detail: Record<string, unknown>;
}

/** 时间轴查询参数 */
export interface TimelineParams {
  days?: number;
  type?: "all" | "emotion" | "assessment" | "chat";
}

/**
 * 获取历史趋势时间轴
 */
export function fetchTimeline(params: TimelineParams = {}): Promise<ApiResponse<TimelineItem[]>> {
  return request.get("/api/trends/timeline", { params }).then((res) => res.data);
}


/** 统计概览响应 */
export interface TrendStats {
  checkinCount: number;
  assessmentCount: number;
  sessionCount: number;
  avgIntensity: number;
}

/** 获取统计概览 */
export function fetchTrendStats(days: number, type: string = "all"): Promise<ApiResponse<TrendStats>> {
  return request.get("/api/trends/stats", { params: { days, type } }).then((res) => res.data);
}

/** 获取情绪趋势 */
export function fetchEmotionTrend(days: number): Promise<ApiResponse<Array<{ date: string; intensity: number }>>> {
  return request.get("/api/trends/emotion-trend", { params: { days } }).then((res) => res.data);
}

/** 获取情绪标签统计 */
export function fetchEmotionTags(days: number): Promise<ApiResponse<Array<{ name: string; value: number }>>> {
  return request.get("/api/trends/emotion-tags", { params: { days } }).then((res) => res.data);
}


/** 获取每日平均情绪强度 */
export function fetchDailyMood(days: number): Promise<ApiResponse<Array<{ date: string; avgIntensity: number }>>> {
  return request.get("/api/trends/daily-mood", { params: { days } }).then((res) => res.data);
}

/** 获取每日AI对话次数 */
export function fetchDailyChats(days: number): Promise<ApiResponse<Array<{ date: string; count: number }>>> {
  return request.get("/api/trends/daily-chats", { params: { days } }).then((res) => res.data);
}

/**
 * 获取月度情绪对比
 * 返回：{ currentMonth: [{type, count}], lastMonth: [{type, count}] }
 */
export function fetchMonthlyEmotionCompare(): Promise<ApiResponse<{
  currentMonth: Array<{ type: string; count: number }>;
  lastMonth: Array<{ type: string; count: number }>;
}>> {
  return request.get("/api/trends/monthly-emotion-compare").then((res) => res.data);
}
