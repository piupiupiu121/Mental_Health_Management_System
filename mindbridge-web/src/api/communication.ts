import request from "./index";
import type { ApiResponse } from "./index";

/** 在线沟通消息 */
export interface CommunicationMessage {
  id: number;
  alertId: number;
  senderType: "counselor" | "user" | "system";
  content: string;
  mine: boolean;
  isRead: number;
  createTime: string;
}

/** 沟通详情 */
export interface CommunicationDetail {
  alertId: number;
  myRole: "counselor" | "user";
  peerName: string;
  messages: CommunicationMessage[];
}

/** 来访者端沟通会话摘要 */
export interface CommunicationThread {
  alertId: number;
  counselorName?: string;
  riskLevel?: "high" | "medium" | "low";
  status?: string;
  lastMessagePreview?: string;
  lastTime?: string;
  unreadCount?: number;
}

/** 获取某预警沟通详情 */
export function getCommunicationMessages(alertId: number): Promise<ApiResponse<CommunicationDetail>> {
  return request.get(`/api/comm/${alertId}/messages`).then((res) => res.data);
}

/** 标记已读 */
export function markCommunicationRead(alertId: number): Promise<ApiResponse<number>> {
  return request.post(`/api/comm/${alertId}/read`).then((res) => res.data);
}

/** 来访者端会话列表 */
export function getMyCommunicationThreads(): Promise<ApiResponse<CommunicationThread[]>> {
  return request.get("/api/comm/my-threads").then((res) => res.data);
}

/** 当前用户未读数（角标） */
export function getCommunicationUnreadCount(): Promise<ApiResponse<{ count: number }>> {
  return request.get("/api/comm/unread-count").then((res) => res.data);
}
