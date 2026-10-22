<script setup lang="ts">
import { ref, watch, nextTick, onMounted, onUnmounted } from "vue";
import { ElMessage } from "element-plus";
import { Promotion, ChatLineRound } from "@element-plus/icons-vue";
import type { Client, StompSubscription, IFrame } from "@stomp/stompjs";
import { createStompClient } from "@/utils/stomp";
import { getCommunicationMessages, markCommunicationRead } from "@/api/communication";
import { getAppointmentCommunicationMessages, markAppointmentCommunicationRead } from "@/api/appointmentCommunication";

const props = withDefaults(
  defineProps<{
    alertId?: number;
    appointmentId?: number;
    peerName: string;
    role: "counselor" | "user";
    canSend?: boolean;
  }>(),
  { alertId: undefined, appointmentId: undefined, canSend: true }
);

interface ChatMessage {
  id: number;
  senderType: "user" | "counselor" | "system";
  content: string;
  mine?: boolean;
  isRead: number;
  createTime: string;
}

const messages = ref<ChatMessage[]>([]);
const msgIds = ref<Set<number>>(new Set());
const loading = ref(false);
const connected = ref(false);
const sending = ref(false);
const input = ref("");
const bodyRef = ref<HTMLElement | null>(null);

let client: Client | null = null;
let subscription: StompSubscription | null = null;

function destination() {
  return props.appointmentId
    ? `/user/queue/appointment-comm/${props.appointmentId}`
    : `/user/queue/comm/${props.alertId}`;
}

function conversationId(): number | undefined {
  return props.appointmentId ?? props.alertId;
}

function isMine(msg: ChatMessage): boolean {
  return msg.senderType !== "system" && msg.senderType === props.role;
}

function formatTime(value?: string): string {
  if (!value) return "";
  return value.replace("T", " ").slice(0, 16);
}

function scrollToBottom() {
  nextTick(() => {
    if (bodyRef.value) {
      bodyRef.value.scrollTop = bodyRef.value.scrollHeight;
    }
  });
}

function appendMessage(msg: ChatMessage) {
  if (msgIds.value.has(msg.id)) return;
  msgIds.value.add(msg.id);
  messages.value.push(msg);
  scrollToBottom();
}

async function loadMessages() {
  const id = conversationId();
  if (!id) return;
  loading.value = true;
  try {
    const res = props.appointmentId
      ? await getAppointmentCommunicationMessages(props.appointmentId)
      : await getCommunicationMessages(props.alertId!);
    if (res.code === 200 && res.data) {
      messages.value = res.data.messages || [];
      msgIds.value = new Set(messages.value.map((m) => m.id));
      scrollToBottom();
      markCurrentRead();
    }
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false;
  }
}

function markCurrentRead() {
  if (props.appointmentId) {
    markAppointmentCommunicationRead(props.appointmentId).catch(() => {});
  } else if (props.alertId) {
    markCommunicationRead(props.alertId).catch(() => {});
  }
}

function onFrame(frame: IFrame) {
  try {
    const msg = JSON.parse(frame.body) as ChatMessage;
    appendMessage(msg);
    if (!isMine(msg)) {
      markCurrentRead();
    }
  } catch {
    // 忽略无法解析的帧
  }
}

function subscribeCurrent() {
  if (!client || !client.connected) return;
  if (subscription) {
    try {
      subscription.unsubscribe();
    } catch {
      // ignore
    }
    subscription = null;
  }
  subscription = client.subscribe(destination(), onFrame);
}

function connect() {
  client = createStompClient(() => {
    connected.value = true;
    subscribeCurrent();
  });
  client.activate();
}

function disconnect() {
  if (subscription) {
    try {
      subscription.unsubscribe();
    } catch {
      // ignore
    }
    subscription = null;
  }
  if (client) {
    try {
      client.deactivate();
    } catch {
      // ignore
    }
    client = null;
  }
  connected.value = false;
}

async function sendMessage() {
  const content = input.value.trim();
  if (!content) return;
  if (!connected.value || !client) {
    ElMessage.warning("连接尚未就绪，请稍候重试");
    return;
  }
  sending.value = true;
  try {
    client.publish({
      destination: props.appointmentId
        ? `/app/appointment-comm/${props.appointmentId}/send`
        : `/app/comm/${props.alertId}/send`,
      body: JSON.stringify({ content }),
    });
    input.value = "";
  } catch {
    ElMessage.error("发送失败，请重试");
  } finally {
    sending.value = false;
  }
}

function onInputKeydown(e: KeyboardEvent) {
  if (e.key === "Enter" && !e.shiftKey) {
    e.preventDefault();
    sendMessage();
  }
}

watch(
  () => [props.alertId, props.appointmentId],
  () => {
    messages.value = [];
    msgIds.value = new Set();
    loadMessages();
    subscribeCurrent();
  },
  { immediate: true }
);

onMounted(connect);
onUnmounted(disconnect);
</script>

<template>
  <div class="comm-chat">
    <!-- 会话头部 -->
    <div class="chat-head">
      <div class="head-avatar">
        <el-icon :size="18"><ChatLineRound /></el-icon>
      </div>
      <div class="head-info">
        <div class="head-name">{{ peerName || "沟通会话" }}</div>
        <div class="head-status">
          <span class="dot" :class="connected ? 'online' : ''" />
          {{ connected ? "实时在线" : "连接中…" }}
        </div>
      </div>
    </div>

    <!-- 消息区 -->
    <div ref="bodyRef" class="chat-body" v-loading="loading">
      <div v-if="messages.length === 0 && !loading" class="empty-tip">
        <el-icon :size="30"><ChatLineRound /></el-icon>
        <p>暂无消息，发送第一条消息开始沟通吧</p>
      </div>
      <div
        v-for="msg in messages"
        :key="msg.id"
        class="msg-row"
        :class="[msg.senderType === 'system' ? 'system' : isMine(msg) ? 'mine' : 'peer']"
      >
        <div v-if="msg.senderType === 'system'" class="sys-bubble">
          {{ msg.content }}
        </div>
        <template v-else>
          <div class="bubble">{{ msg.content }}</div>
          <div class="msg-meta">
            <span>{{ isMine(msg) ? "我" : msg.senderType === "counselor" ? "疏导师" : "来访者" }}</span>
            <span>{{ formatTime(msg.createTime) }}</span>
          </div>
        </template>
      </div>
    </div>

    <!-- 输入区 -->
    <div class="chat-input">
      <template v-if="canSend">
        <el-input
          v-model="input"
          type="textarea"
          :rows="2"
          resize="none"
          maxlength="2000"
          show-word-limit
          placeholder="输入想说的话，Enter 发送，Shift+Enter 换行"
          @keydown="onInputKeydown"
        />
        <el-button
          type="primary"
          :icon="Promotion"
          :loading="sending"
          :disabled="!connected"
          @click="sendMessage"
        >
          发送
        </el-button>
      </template>
      <div v-else class="closed-tip">该案例已结案，当前仅可查看历史沟通记录</div>
    </div>
  </div>
</template>

<style scoped>
.comm-chat {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 420px;
  background: #fff;
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid rgba(47, 107, 98, 0.12);
}

.chat-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 16px;
  border-bottom: 1px solid #eef1f6;
  background: #fafbfc;
}

.head-avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  background: var(--mb-primary);
}

.head-name {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d2a;
}

.head-status {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: #6b7973;
}

.dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #8a9691;
}

.dot.online {
  background: #67c23a;
}

.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  background: #f7f9fc;
}

.empty-tip {
  margin: auto;
  text-align: center;
  color: #b3b8c0;
}

.empty-tip p {
  margin: 8px 0 0;
  font-size: 14px;
}

.msg-row {
  display: flex;
  flex-direction: column;
}

.msg-row.mine {
  align-items: flex-end;
}

.msg-row.peer {
  align-items: flex-start;
}

.bubble {
  max-width: 78%;
  padding: 10px 14px;
  font-size: 14px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
  border-radius: 12px;
}

.msg-row.mine .bubble {
  background: var(--mb-primary);
  color: #fff;
  border-bottom-right-radius: 3px;
}

.msg-row.peer .bubble {
  background: #fff;
  color: #1f2d2a;
  border: 1px solid #e6ebf2;
  border-bottom-left-radius: 3px;
}

.msg-meta {
  display: flex;
  gap: 8px;
  font-size: 13px;
  color: #b3b8c0;
  margin-top: 4px;
}

.msg-row.system {
  align-items: center;
}

.sys-bubble {
  max-width: 88%;
  background: rgba(47, 107, 98, 0.08);
  color: #6a7078;
  font-size: 12.5px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
  padding: 10px 14px;
  border-radius: 10px;
  border: 1px dashed rgba(47, 107, 98, 0.25);
}

.chat-input {
  display: flex;
  gap: 10px;
  align-items: flex-end;
  padding: 12px 14px;
  border-top: 1px solid #eef1f6;
  background: #fff;
}

.chat-input .el-textarea {
  flex: 1;
}

.chat-input .el-button {
  height: 56px;
}

.closed-tip {
  flex: 1;
  text-align: center;
  color: #6b7973;
  font-size: 14px;
  padding: 18px 0;
}

/* Final visual pass */
.comm-chat { border-color: var(--mb-border); background: var(--mb-card); }
.chat-head { border-bottom-color: var(--mb-border); background: var(--mb-surface-muted); }
.head-avatar { border-radius: 8px; }
.chat-body { background: var(--mb-bg); }
.msg-row.mine .bubble { border-bottom-right-radius: 3px; }
.msg-row.peer .bubble { border-color: var(--mb-border); border-bottom-left-radius: 3px; }
.sys-bubble { border-radius: 8px; }
.chat-input { border-top-color: var(--mb-border); background: var(--mb-card); }
</style>
