import request from "./index";
import type { ApiResponse } from "./index";

/* ===== 绫诲瀷瀹氫箟 ===== */

/** 浼氳瘽 */
export interface ChatSession {
  id: number;
  title: string;
  lastMessage: string;
  updatedAt: string;
  messageCount: number;
}

/** 娑堟伅 */
export interface ChatMessage {
  id: number;
  sessionId: number;
  role: "user" | "ai";
  content: string;
  timestamp: string;
  emotionTags?: string[];
}

/** 婊℃剰搴﹁瘎浠峰弬鏁?*/
export interface SatisfactionParams {
  sessionId: number;
  rating: "helpful" | "neutral" | "unhelpful";
}

/* ===== API 鏂规硶 ===== */

/**
 * 鑾峰彇褰撳墠鐢ㄦ埛鐨勬墍鏈変細璇濆垪琛? * GET /api/chat/sessions
 */
export function getSessions(): Promise<ApiResponse<ChatSession[]>> {
  return request.get("/api/chat/sessions").then((res) => res.data);
}

/**
 * 鏂板缓涓€涓枏瀵间細璇? * POST /api/chat/new-session
 */
export function newSession(): Promise<ApiResponse<ChatSession>> {
  return request.post("/api/chat/new-session").then((res) => res.data);
}

/**
 * 鑾峰彇鎸囧畾浼氳瘽鐨勬秷鎭垪琛? * GET /api/chat/messages/:sessionId
 */
export function getMessages(sessionId: number): Promise<ApiResponse<ChatMessage[]>> {
  return request.get(`/api/chat/messages/${sessionId}`).then((res) => res.data);
}

/**
 * 鍙戦€佹秷鎭紙闈炴祦寮忥級
 * POST /api/chat/send
 */
export function sendMessage(
  sessionId: number,
  content: string,
  styleKey: string = "guided_listening"
): Promise<ApiResponse<ChatMessage>> {
  return request
    .post("/api/chat/send", { sessionId, content, styleKey })
    .then((res) => res.data);
}

/**
 * 缁撴潫鎸囧畾浼氳瘽
 * POST /api/chat/end-session
/** 绉嶅湀锛堣蒋鍒犻櫎锛夋寚瀹氫細璇? * PUT /api/chat/sessions/:sessionId/hide
 */
export function deleteSession(sessionId: number): Promise<ApiResponse<void>> {
  return request.put(`/api/chat/sessions/${sessionId}/hide`).then((res) => res.data);
}

/** 钂嬮栨寚瀹氫細璇? * POST /api/chat/end-session
 */
export function endSession(sessionId: number): Promise<ApiResponse<void>> {
  return request.post("/api/chat/end-session", { sessionId }).then((res) => res.data);
}

/**
 * 鎻愪氦婊℃剰搴﹁瘎浠? * POST /api/chat/satisfaction
 */
export function submitSatisfaction(
  params: SatisfactionParams
): Promise<ApiResponse<void>> {
  return request.post("/api/chat/satisfaction", params).then((res) => res.data);
}
