import request from "./index";
import type { ApiResponse } from "./index";


/**
 * 流式发送消息，通过 SSE 逐字接收 AI 回复
 * POST /api/chat/send-stream
 *
 * @param onDelta - 每次收到文本片段的回调
 * @param onDone - 流结束的回调
 * @param onError - 出错的回调
 */
export function sendMessageStream(
  sessionId: number,
  content: string,
  styleKey: string,
  onDelta: (delta: string) => void,
  onDone: () => void,
  onError: (err: Error) => void
): { abort: () => void } {
  const token = localStorage.getItem('token');
  const BASE_URL = 'http://localhost:8081';
  const controller = new AbortController();

  fetch(BASE_URL + '/api/chat/send-stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: 'Bearer ' + (token || ''),
    },
    body: JSON.stringify({ sessionId, content, styleKey }),
    signal: controller.signal,
  })
    .then(async (response) => {
      if (!response.ok) {
        const errText = await response.text().catch(() => '');
        onError(new Error('HTTP ' + response.status + ': ' + errText));
        return;
      }

      const reader = response.body!.getReader();
      const decoder = new TextDecoder();
      let buffer = '';

      while (true) {
        const { done, value } = await reader.read();
        if (done) break;

        buffer += decoder.decode(value, { stream: true });

        // SSE 协议：消息以换行分隔，每行以 data: 开头
        const parts = buffer.split('\n');
        buffer = parts.pop() || '';

        for (const line of parts) {
          const trimmed = line.trim();
          if (!trimmed) continue;

          // SSE 格式：'data:' 开头，后面可能跟空格
          const dataPrefix = 'data:';
          if (trimmed.startsWith(dataPrefix)) {
            let raw = trimmed.substring(dataPrefix.length);
            if (raw.startsWith(' ')) {
              raw = raw.substring(1);
            }

            const data = raw.trim();
            if (data === '[DONE]') {
              onDone();
              return;
            }
            try {
              const parsed = JSON.parse(data);
              if (parsed.delta) {
                onDelta(parsed.delta);
              } else if (parsed.error) {
                onError(new Error(parsed.error));
                return;
              }
            } catch (e) {
              // 忽略解析失败的行
            }
          }
        }
      }

      // 流自然结束
      onDone();
    })
    .catch((err) => {
      if (err.name === 'AbortError') return;
      onError(err);
    });

  return { abort: () => controller.abort() };
}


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
