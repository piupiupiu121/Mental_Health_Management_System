import request from "./index";
import type { ApiResponse } from "./index";

/* ===== 类型定义 ===== */

/** 会话 */
export interface ChatSession {
  id: number;
  title: string;
  lastMessage: string;
  updatedAt: string;
}

/** 消息 */
export interface ChatMessage {
  id: number;
  sessionId: number;
  role: "user" | "ai";
  content: string;
  timestamp: string;
  emotionTags?: string[];
}

/** 满意度评价参数 */
export interface SatisfactionParams {
  sessionId: number;
  rating: "helpful" | "neutral" | "unhelpful";
}

/* ===== API 方法 ===== */

/**
 * 获取当前用户的所有会话列表
 * GET /api/chat/sessions
 */
export function getSessions(): Promise<ApiResponse<ChatSession[]>> {
  return request.get("/api/chat/sessions").then((res) => res.data);
}

/**
 * 新建一个疏导会话
 * POST /api/chat/new-session
 */
export function newSession(): Promise<ApiResponse<ChatSession>> {
  return request.post("/api/chat/new-session").then((res) => res.data);
}

/**
 * 获取指定会话的消息列表
 * GET /api/chat/messages/:sessionId
 */
export function getMessages(sessionId: number): Promise<ApiResponse<ChatMessage[]>> {
  return request.get(`/api/chat/messages/${sessionId}`).then((res) => res.data);
}

/**
 * 发送消息（非流式）
 * POST /api/chat/send
 */
export function sendMessage(
  sessionId: number,
  content: string
): Promise<ApiResponse<ChatMessage>> {
  return request
    .post("/api/chat/send", { sessionId, content })
    .then((res) => res.data);
}

/**
 * 结束指定会话
 * POST /api/chat/end-session
 */
export function endSession(sessionId: number): Promise<ApiResponse<void>> {
  return request.post("/api/chat/end-session", { sessionId }).then((res) => res.data);
}

/**
 * 提交满意度评价
 * POST /api/chat/satisfaction
 */
export function submitSatisfaction(
  params: SatisfactionParams
): Promise<ApiResponse<void>> {
  return request.post("/api/chat/satisfaction", params).then((res) => res.data);
}
