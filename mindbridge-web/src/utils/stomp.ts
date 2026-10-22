import { Client } from "@stomp/stompjs";

/**
 * 创建 STOMP 客户端（在线沟通实时消息）
 * - 浏览器原生 WebSocket，JWT 通过 CONNECT 帧 Authorization 头传递
 * - 断线自动重连，onConnect 回调在每次（重）连接后执行
 */
export function createStompClient(
  onConnect: () => void,
  onError?: (message: string) => void,
  onDisconnect?: () => void,
): Client {
  const token = localStorage.getItem("token") || "";
  const wsUrl =
    (import.meta.env.VITE_WS_URL as string | undefined) ||
    `${location.protocol === "https:" ? "wss" : "ws"}://${location.host}/ws/chat`;

  const client = new Client({
    brokerURL: wsUrl,
    connectHeaders: {
      Authorization: `Bearer ${token}`,
    },
    // 心跳与自动重连
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
    reconnectDelay: 4000,
    // 收到 ERROR 帧时给出提示，避免无响应
    onStompError: (frame) => {
      const message = frame.headers["message"] || frame.body || "STOMP 连接失败";
      console.error("STOMP 错误", message);
      onError?.(message);
    },
    onWebSocketError: (event) => {
      console.error("WebSocket 连接失败", event);
      onError?.("WebSocket 连接失败，请检查后端服务和 WebSocket 地址");
    },
    onWebSocketClose: () => {
      onDisconnect?.();
    },
  });

  client.onConnect = () => {
    onConnect();
  };

  return client;
}
