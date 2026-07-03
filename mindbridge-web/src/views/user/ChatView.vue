<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted, nextTick, watch } from "vue";
import { ElMessage } from "element-plus";
import {
  ChatDotRound,
  EditPen,
  Position,
  Expand,
  Fold,
  Close,
} from "@element-plus/icons-vue";
import { useUserStore } from "@/stores/user";
import * as chatApi from "@/api/chat";
import type { ChatSession, ChatMessage } from "@/api/chat";

const userStore = useUserStore();

/* ===== 响应式状态 ===== */

/** 会话列表 */
const sessions = ref<ChatSession[]>([]);
/** 当前会话 ID */
const currentSessionId = ref<number | null>(null);
/** 消息列表 */
const messages = ref<ChatMessage[]>([]);
/** 输入框文本 */
const inputText = ref("");
/** 是否正在加载（发送后等待 AI 回复） */
const isLoading = ref(false);
/** 是否显示满意度反馈 */
const showSatisfaction = ref(false);
/** 是否已提交满意度 */
const submittedSatisfaction = ref(false);
/** 会话是否已结束 */
const isSessionEnded = ref(false);
/** 页面初始化加载中 */
const pageLoading = ref(true);

/* ===== 移动端状态 ===== */
const isMobile = ref(false);
const mobileSidebarOpen = ref(false);

/* ===== DOM 引用 ===== */
const messageAreaRef = ref<HTMLDivElement | null>(null);

/* ===== 计算属性 ===== */

/** 当前选中的会话对象 */
const currentSession = computed(() =>
  sessions.value.find((s) => s.id === currentSessionId.value) ?? null
);

/** 用户头像首字母 */
const userInitial = computed(() => {
  const name = userStore.username || "\u6211";
  return name.charAt(0).toUpperCase();
});

/** 当前会话是否可发送消息 */
const canSend = computed(() => {
  return (
    currentSessionId.value !== null &&
    inputText.value.trim().length > 0 &&
    !isLoading.value &&
    !showSatisfaction.value &&
    !isSessionEnded.value
  );
});

/* ===== 相对时间格式化 ===== */
function formatRelativeTime(timestamp: string): string {
  if (!timestamp) return "";
  const now = Date.now();
  const t = new Date(timestamp).getTime();
  const diff = now - t;
  const seconds = Math.floor(diff / 1000);
  if (seconds < 60) return "\u521A\u521A";
  const minutes = Math.floor(seconds / 60);
  if (minutes < 60) return `${minutes}\u5206\u949F\u524D`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours}\u5C0F\u65F6\u524D`;
  const days = Math.floor(hours / 24);
  if (days < 7) return `${days}\u5929\u524D`;
  return new Date(timestamp).toLocaleDateString("zh-CN", {
    month: "short",
    day: "numeric",
  });
}

/* ===== 消息列表自动滚动到底部 ===== */
async function scrollToBottom(smooth = true) {
  await nextTick();
  if (messageAreaRef.value) {
    messageAreaRef.value.scrollTo({
      top: messageAreaRef.value.scrollHeight,
      behavior: smooth ? "smooth" : "instant",
    });
  }
}

/* ===== 核心操作 ===== */

/**
 * 切换到指定会话，加载其消息
 */
async function switchSession(sessionId: number) {
  if (sessionId === currentSessionId.value) return;
  currentSessionId.value = sessionId;
  showSatisfaction.value = false;
  submittedSatisfaction.value = false;
  isSessionEnded.value = false;
  messages.value = [];
  if (isMobile.value) mobileSidebarOpen.value = false;
  try {
    const res = await chatApi.getMessages(sessionId);
    if (res.code === 200 && res.data) {
      messages.value = res.data;
    }
  } catch {
    // 请求失败时保持空消息列表
  }
  await scrollToBottom(false);
}

/**
 * 创建新会话
 */
async function createNewSession() {
  try {
    const res = await chatApi.newSession();
    if (res.code === 200 && res.data) {
      const session = res.data;
      sessions.value.unshift(session);
      currentSessionId.value = session.id;
      messages.value = [];
      showSatisfaction.value = false;
      submittedSatisfaction.value = false;
      isSessionEnded.value = false;
      if (isMobile.value) mobileSidebarOpen.value = false;
    }
  } catch {
    ElMessage.error("\u521B\u5EFA\u4F1A\u8BDD\u5931\u8D25\uFF0C\u8BF7\u68C0\u67E5\u7F51\u7EDC");
  }
}

/**
 * 发送消息
 */
async function handleSend() {
  if (!canSend.value) return;
  const content = inputText.value.trim();
  inputText.value = "";

  // 追加用户消息（立即显示）
  const userMsg: ChatMessage = {
    id: Date.now(),
    sessionId: currentSessionId.value!,
    role: "user",
    content,
    timestamp: new Date().toISOString(),
  };
  messages.value.push(userMsg);
  await scrollToBottom(true);

  // 更新左侧列表的最后一条消息和标题
  const session = sessions.value.find((s) => s.id === currentSessionId.value);
  if (session) {
    session.lastMessage = content;
    if (session.title === "\u65B0\u7684\u758F\u5BFC\u5BF9\u8BDD" || !session.title) {
      session.title = content.length > 20 ? content.slice(0, 20) + "..." : content;
    }
  }

  // 调用后端 API 获取 AI 回复
  isLoading.value = true;
  try {
    const res = await chatApi.sendMessage(currentSessionId.value!, content);
    if (res.code === 200 && res.data) {
      messages.value.push(res.data);
    }
    isLoading.value = false;
    await scrollToBottom(true);
  } catch {
    isLoading.value = false;
    ElMessage.error("\u8BF7\u6C42\u5931\u8D25\uFF0C\u8BF7\u7A0D\u540E\u91CD\u8BD5");
  }
}

/**
 * 结束当前会话
 */
async function endCurrentSession() {
  showSatisfaction.value = true;
  isSessionEnded.value = true;
  try {
    await chatApi.endSession(currentSessionId.value!);
  } catch {
    // 后端未就绪，仅前端处理
  }
}

/**
 * 提交满意度评价
 */
async function handleSatisfaction(rating: "helpful" | "neutral" | "unhelpful") {
  if (submittedSatisfaction.value) return;
  submittedSatisfaction.value = true;
  try {
    await chatApi.submitSatisfaction({
      sessionId: currentSessionId.value!,
      rating,
    });
    ElMessage.success("\u611F\u8C22\u60A8\u7684\u53CD\u9988\uFF01");
  } catch {
    ElMessage.success("\u611F\u8C22\u60A8\u7684\u53CD\u9988\uFF01");
  }
}

/* ===== 键盘事件 ===== */

/** Enter 发送，Shift+Enter 换行 */
function handleKeydown(e: KeyboardEvent) {
  if (e.key === "Enter" && !e.shiftKey) {
    e.preventDefault();
    handleSend();
  }
}

/* ===== 移动端侧边栏 ===== */
function toggleMobileSidebar() {
  mobileSidebarOpen.value = !mobileSidebarOpen.value;
}

function closeMobileSidebar() {
  mobileSidebarOpen.value = false;
}

function checkMobile() {
  isMobile.value = window.innerWidth < 768;
  if (!isMobile.value) {
    mobileSidebarOpen.value = false;
  }
}

/* ===== 初始化 ===== */
async function initPage() {
  pageLoading.value = true;
  try {
    const res = await chatApi.getSessions();
    if (res.code === 200 && res.data && res.data.length > 0) {
      sessions.value = res.data;
      await switchSession(res.data[0].id);
    } else {
      await createNewSession();
    }
  } catch {
    // 后端未就绪，保留空状态
    pageLoading.value = false;
  } finally {
    pageLoading.value = false;
  }
}

/* ===== 生命周期 ===== */
onMounted(() => {
  checkMobile();
  window.addEventListener("resize", checkMobile);
  initPage();
});

onUnmounted(() => {
  window.removeEventListener("resize", checkMobile);
});

/* 监听消息变化自动滚动 */
watch(
  () => messages.value.length,
  () => {
    scrollToBottom(true);
  }
);
</script>

<template>
  <div class="chat-page">
    <!-- 移动端顶部栏 -->
    <div v-if="isMobile" class="mobile-header">
      <button class="mobile-menu-btn" @click="toggleMobileSidebar">
        <el-icon :size="22"><Fold v-if="mobileSidebarOpen" /><Expand v-else /></el-icon>
      </button>
      <span class="mobile-title">{{ currentSession?.title || "\u65B0\u7684\u758F\u5BFC\u5BF9\u8BDD" }}</span>
    </div>

    <!-- 移动端遮罩 -->
    <div
      v-if="isMobile && mobileSidebarOpen"
      class="mobile-overlay"
      @click="closeMobileSidebar"
    />

    <!-- ===== 左侧：会话历史列表 ===== -->
    <aside
      class="chat-sidebar"
      :class="{
        'sidebar-mobile-open': isMobile && mobileSidebarOpen,
      }"
    >
      <!-- 新建对话按钮 -->
      <div class="sidebar-header">
        <button class="new-chat-btn" @click="createNewSession">
          <el-icon :size="18"><EditPen /></el-icon>
          <span>\u65B0\u5EFA\u5BF9\u8BDD</span>
        </button>
      </div>

      <!-- 会话列表 -->
      <div class="session-list">
        <!-- 空状态 -->
        <div v-if="sessions.length === 0" class="empty-state">
          <el-icon :size="40" color="#c8d0dc"><ChatDotRound /></el-icon>
          <p>\u6682\u65E0\u5BF9\u8BDD\u8BB0\u5F55</p>
        </div>

        <!-- 列表项 -->
        <div
          v-for="session in sessions"
          :key="session.id"
          class="session-item"
          :class="{ active: session.id === currentSessionId }"
          @click="switchSession(session.id)"
        >
          <div class="session-info">
            <div class="session-title">{{ session.title || "\u65B0\u7684\u758F\u5BFC\u5BF9\u8BDD" }}</div>
            <div class="session-preview">{{ session.lastMessage || "\u6682\u65E0\u6D88\u606F" }}</div>
          </div>
        </div>
      </div>
    </aside>

    <!-- ===== 右侧：对话主区域 ===== -->
    <div class="chat-main">
      <!-- 加载中 -->
      <div v-if="pageLoading" class="loading-overlay">
        <div class="loading-spinner" />
        <span>\u6B63\u5728\u52A0\u8F7D...</span>
      </div>

      <template v-else>
        <!-- 顶部状态栏 -->
        <div class="chat-header">
          <div class="header-left">
            <el-icon :size="20" color="#6C9BCF"><ChatDotRound /></el-icon>
            <span class="header-title">
              {{ currentSession?.title || "\u65B0\u7684\u758F\u5BFC\u5BF9\u8BDD" }}
            </span>
          </div>
          <button
            v-if="currentSessionId && !showSatisfaction && !isSessionEnded"
            class="end-session-btn"
            @click="endCurrentSession"
          >
            <el-icon :size="16"><Close /></el-icon>
            \u7ED3\u675F\u4F1A\u8BDD
          </button>
        </div>

        <!-- 对话消息区 -->
        <div
          ref="messageAreaRef"
          class="message-area"
        >
          <!-- 空状态引导 -->
          <div v-if="messages.length === 0" class="message-greeting">
            <div class="greeting-icon">
              <svg width="56" height="56" viewBox="0 0 56 56" fill="none">
                <circle cx="28" cy="28" r="26" fill="#6C9BCF" opacity="0.10" />
                <circle cx="28" cy="28" r="18" fill="#7DCEA0" opacity="0.15" />
                <path d="M28 16 L28 24 M28 32 L28 40 M18 28 L24 28 M32 28 L38 28"
                  stroke="#6C9BCF" stroke-width="2" stroke-linecap="round" opacity="0.5" />
                <circle cx="28" cy="28" r="5" fill="#6C9BCF" opacity="0.6" />
              </svg>
            </div>
            <h3>\u5F00\u59CB\u4F60\u7684\u758F\u5BFC\u5BF9\u8BDD</h3>
            <p>\u65E0\u8BBA\u4F60\u6B63\u5728\u7ECF\u5386\u4EC0\u4E48\uFF0C\u6211\u90FD\u5728\u8FD9\u91CC\u503E\u542C\u3002</p>
            <p class="greeting-hint">\u5728\u4E0B\u65B9\u8F93\u5165\u4F60\u60F3\u8BF4\u7684\u8BDD\uFF0C\u5F00\u59CB\u5BF9\u8BDD\u5427</p>
          </div>

          <!-- 消息列表 -->
          <div
            v-for="(msg, idx) in messages"
            :key="msg.id || idx"
            class="message-wrapper"
            :class="msg.role"
          >
            <!-- AI 消息的情绪标签 -->
            <div
              v-if="msg.role === 'ai' && msg.emotionTags && msg.emotionTags.length > 0"
              class="emotion-tags"
            >
              <span
                v-for="(tag, tagIdx) in msg.emotionTags"
                :key="tagIdx"
                class="emotion-tag"
              >
                #{{ tag }}
              </span>
            </div>

            <!-- 消息气泡 -->
            <div class="message-bubble">
              <!-- 头像 -->
              <div class="msg-avatar">
                <span v-if="msg.role === 'user'" class="user-avatar-text">
                  {{ userInitial }}
                </span>
                <el-icon v-else :size="20" color="#6C9BCF"><ChatDotRound /></el-icon>
              </div>

              <!-- 消息正文 -->
              <div class="msg-content">
                <div class="msg-text">{{ msg.content }}</div>
                <div class="msg-time">{{ formatRelativeTime(msg.timestamp) }}</div>
              </div>
            </div>
          </div>

          <!-- 加载指示器（AI 正在回复） -->
          <div v-if="isLoading" class="message-wrapper ai">
            <div class="message-bubble">
              <div class="msg-avatar ai">
                <el-icon :size="20" color="#6C9BCF"><ChatDotRound /></el-icon>
              </div>
              <div class="msg-content">
                <div class="typing-indicator">
                  <span></span>
                  <span></span>
                  <span></span>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- 满意度反馈 -->
        <div v-if="showSatisfaction" class="satisfaction-bar">
          <span class="satisfaction-label">\u672C\u6B21\u5BF9\u8BDD\u662F\u5426\u5BF9\u60A8\u6709\u5E2E\u52A9\uFF1F</span>
          <div class="satisfaction-buttons">
            <button
              class="sat-btn"
              :class="{ submitted: submittedSatisfaction }"
              :disabled="submittedSatisfaction"
              @click="handleSatisfaction('helpful')"
            >
              \u6709\u5E2E\u52A9 &#x1F60A;
            </button>
            <button
              class="sat-btn"
              :class="{ submitted: submittedSatisfaction }"
              :disabled="submittedSatisfaction"
              @click="handleSatisfaction('neutral')"
            >
              \u4E00\u822C &#x1F610;
            </button>
            <button
              class="sat-btn"
              :class="{ submitted: submittedSatisfaction }"
              :disabled="submittedSatisfaction"
              @click="handleSatisfaction('unhelpful')"
            >
              \u65E0\u5E2E\u52A9 &#x1F61E;
            </button>
          </div>
        </div>

        <!-- 底部输入区 -->
        <div class="input-area">
          <div class="input-wrapper">
            <textarea
              v-model="inputText"
              class="chat-input"
              :rows="3"
              placeholder="\u5728\u8FD9\u91CC\u503E\u8BC9\u4F60\u7684\u5FC3\u4E8B...\uFF08AI \u4F1A\u4E3A\u4F60\u4FDD\u5BC6\uFF09"
              :disabled="showSatisfaction || isSessionEnded || isLoading"
              @keydown="handleKeydown"
            />
            <button
              class="send-btn"
              :disabled="!canSend"
              @click="handleSend"
            >
              <el-icon :size="22"><Position /></el-icon>
            </button>
          </div>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
/* ===== 页面根容器 ===== */
.chat-page {
  display: flex;
  height: 100%;
  background: linear-gradient(135deg, #f0f4f8 0%, #f8fafc 50%, #f0f4f8 100%);
  overflow: hidden;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto,
    "Noto Sans SC", "PingFang SC", "Microsoft YaHei", sans-serif;
}

/* ===== 移动端顶部栏 ===== */
.mobile-header {
  display: none;
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  z-index: 100;
  height: 52px;
  padding: 0 16px;
  background: #fff;
  border-bottom: 1px solid rgba(108, 155, 207, 0.10);
  align-items: center;
  gap: 10px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.04);
}

.mobile-menu-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: #606266;
  cursor: pointer;
  flex-shrink: 0;
  transition: background 0.2s;
}

.mobile-menu-btn:hover {
  background: rgba(108, 155, 207, 0.08);
  color: #6c9bcf;
}

.mobile-title {
  font-size: 16px;
  font-weight: 600;
  color: #2c3e50;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* ===== 移动端遮罩 ===== */
.mobile-overlay {
  position: fixed;
  inset: 0;
  z-index: 200;
  background: rgba(0, 0, 0, 0.30);
  backdrop-filter: blur(2px);
  -webkit-backdrop-filter: blur(2px);
  animation: fadeIn 0.2s ease;
}

@keyframes fadeIn {
  from { opacity: 0; }
  to { opacity: 1; }
}

/* ===== 左侧会话列表 ===== */
.chat-sidebar {
  width: 260px;
  min-width: 260px;
  background: #fff;
  border-right: 1px solid rgba(108, 155, 207, 0.08);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  transition: width 0.28s ease;
}

.sidebar-header {
  padding: 16px;
  border-bottom: 1px solid #f0f2f5;
}

.new-chat-btn {
  width: 100%;
  height: 42px;
  border: none;
  border-radius: 21px;
  background: linear-gradient(135deg, #6c9bcf 0%, #7dcea0 100%);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 1px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  transition: all 0.3s ease;
}

.new-chat-btn:hover {
  transform: translateY(-1px);
  box-shadow: 0 4px 14px rgba(108, 155, 207, 0.30);
  opacity: 0.93;
}

.new-chat-btn:active {
  transform: translateY(0);
}

.session-list {
  flex: 1;
  overflow-y: auto;
  padding: 8px;
}

.session-list::-webkit-scrollbar {
  width: 4px;
}

.session-list::-webkit-scrollbar-thumb {
  background: #d0d8e0;
  border-radius: 2px;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 48px 20px;
  color: #a0b0c0;
  font-size: 14px;
  gap: 12px;
}

.empty-state p {
  margin: 0;
  color: #b8c4d0;
}

.session-item {
  padding: 12px 14px;
  border-radius: 10px;
  cursor: pointer;
  transition: all 0.2s ease;
  margin-bottom: 2px;
}

.session-item:hover {
  background: #f5f7fa;
}

.session-item.active {
  background: #eef4fb;
}

.session-info {
  overflow: hidden;
}

.session-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-item.active .session-title {
  color: #6c9bcf;
}

.session-preview {
  font-size: 12px;
  color: #909399;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  line-height: 1.4;
}

/* ===== 右侧对话主区域 ===== */
.chat-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  position: relative;
  min-width: 0;
}

/* ===== 加载中 ===== */
.loading-overlay {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  gap: 16px;
  color: #8a9aac;
  font-size: 14px;
}

.loading-spinner {
  width: 32px;
  height: 32px;
  border: 3px solid #e0e8f0;
  border-top-color: #6c9bcf;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

/* ===== 顶部状态栏 ===== */
.chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 20px;
  background: #fff;
  border-bottom: 1px solid rgba(108, 155, 207, 0.08);
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.03);
  flex-shrink: 0;
  z-index: 10;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 8px;
  overflow: hidden;
}

.header-title {
  font-size: 16px;
  font-weight: 600;
  color: #2c3e50;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.end-session-btn {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 8px 16px;
  border: 1px solid #e8ecf1;
  border-radius: 20px;
  background: #fafbfc;
  color: #909399;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
  flex-shrink: 0;
}

.end-session-btn:hover {
  border-color: #f56c6c;
  color: #f56c6c;
  background: #fef5f5;
}

/* ===== 对话消息区 ===== */
.message-area {
  flex: 1;
  overflow-y: auto;
  padding: 20px 24px;
  background: linear-gradient(180deg, #f8fafc 0%, #f0f5fa 100%);
  scroll-behavior: smooth;
}

.message-area::-webkit-scrollbar {
  width: 5px;
}

.message-area::-webkit-scrollbar-thumb {
  background: #d8e0e8;
  border-radius: 3px;
}

/* 引导语 */
.message-greeting {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 60px 20px;
  text-align: center;
}

.greeting-icon {
  margin-bottom: 16px;
}

.message-greeting h3 {
  font-size: 20px;
  font-weight: 700;
  color: #2c3e50;
  margin: 0 0 8px;
}

.message-greeting p {
  font-size: 14px;
  color: #8a9aac;
  margin: 0;
  line-height: 1.8;
}

.greeting-hint {
  margin-top: 12px !important;
  font-size: 13px !important;
  color: #a0b0c0 !important;
}

/* ===== 消息包装 ===== */
.message-wrapper {
  margin-bottom: 16px;
  animation: msgSlideIn 0.3s ease;
}

@keyframes msgSlideIn {
  from { opacity: 0; transform: translateY(10px); }
  to { opacity: 1; transform: translateY(0); }
}

/* ===== 情绪标签 ===== */
.emotion-tags {
  display: flex;
  gap: 6px;
  margin-bottom: 6px;
  padding-left: 44px;
}

.emotion-tag {
  display: inline-block;
  padding: 2px 10px;
  font-size: 12px;
  color: #7DCEA0;
  background: rgba(125, 206, 160, 0.10);
  border-radius: 10px;
  line-height: 1.6;
}

/* ===== 消息气泡 ===== */
.message-bubble {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  max-width: 80%;
}

/* 用户消息：靠右 */
.message-wrapper.user .message-bubble {
  flex-direction: row-reverse;
  margin-left: auto;
}

/* AI 消息：靠左 */
.message-wrapper.ai .message-bubble {
  flex-direction: row;
  margin-right: auto;
}

/* ===== 头像 ===== */
.msg-avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.message-wrapper.user .msg-avatar {
  background: linear-gradient(135deg, #6c9bcf, #7dcea0);
}

.message-wrapper.ai .msg-avatar {
  background: rgba(108, 155, 207, 0.10);
}

.user-avatar-text {
  font-size: 14px;
  font-weight: 700;
  color: #fff;
}

/* ===== 消息正文容器 ===== */
.msg-content {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.msg-text {
  padding: 12px 16px;
  font-size: 15px;
  line-height: 1.7;
  color: #303133;
  word-break: break-word;
  white-space: pre-wrap;
}

/* 用户气泡样式 */
.message-wrapper.user .msg-text {
  background: #e8f4fd;
  border-radius: 16px 16px 4px 16px;
}

/* AI 气泡样式 */
.message-wrapper.ai .msg-text {
  background: #f5f5f5;
  border-radius: 16px 16px 16px 4px;
}

.msg-time {
  font-size: 11px;
  color: #b0b8c4;
  margin-top: 4px;
  padding: 0 4px;
}

.message-wrapper.user .msg-time {
  text-align: right;
}

.message-wrapper.ai .msg-time {
  text-align: left;
}

/* ===== 打字机指示器 ===== */
.typing-indicator {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 12px 20px;
}

.typing-indicator span {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #b0c4d8;
  animation: typingDot 1.4s ease-in-out infinite;
}

.typing-indicator span:nth-child(2) {
  animation-delay: 0.2s;
}

.typing-indicator span:nth-child(3) {
  animation-delay: 0.4s;
}

@keyframes typingDot {
  0%, 60%, 100% { transform: translateY(0); opacity: 0.4; }
  30% { transform: translateY(-6px); opacity: 1; }
}

/* ===== 满意度反馈 ===== */
.satisfaction-bar {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 14px 20px;
  background: #fff;
  border-top: 1px solid #f0f2f5;
  flex-shrink: 0;
}

.satisfaction-label {
  font-size: 14px;
  color: #606266;
  font-weight: 500;
}

.satisfaction-buttons {
  display: flex;
  gap: 10px;
}

.sat-btn {
  padding: 8px 18px;
  border: 1px solid #e0e8f0;
  border-radius: 20px;
  background: #fafbfc;
  color: #606266;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.sat-btn:hover:not(:disabled) {
  border-color: #6c9bcf;
  color: #6c9bcf;
  background: #f0f6fc;
}

.sat-btn:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.sat-btn.submitted {
  border-color: #c8d0dc;
  background: #f0f2f5;
  color: #b0b8c4;
}

/* ===== 底部输入区 ===== */
.input-area {
  background: #fff;
  border-top: 1px solid #f0f2f5;
  padding: 12px 20px 16px;
  flex-shrink: 0;
}

.input-wrapper {
  display: flex;
  align-items: flex-end;
  gap: 10px;
}

.chat-input {
  flex: 1;
  padding: 10px 14px;
  border: 1px solid #e0e8f0;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  font-family: inherit;
  color: #303133;
  background: #fafbfc;
  resize: none;
  outline: none;
  transition: border-color 0.2s, box-shadow 0.2s;
  min-height: 48px;
  max-height: 120px;
}

.chat-input:focus {
  border-color: #6c9bcf;
  box-shadow: 0 0 0 2px rgba(108, 155, 207, 0.12);
  background: #fff;
}

.chat-input::placeholder {
  color: #b8c4d0;
}

.chat-input:disabled {
  background: #f5f7fa;
  color: #c0c8d0;
  cursor: not-allowed;
}

.send-btn {
  width: 44px;
  height: 44px;
  border: none;
  border-radius: 50%;
  background: linear-gradient(135deg, #6c9bcf 0%, #7dcea0 100%);
  color: #fff;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: all 0.3s ease;
  padding: 0;
}

.send-btn:hover:not(:disabled) {
  transform: scale(1.05);
  box-shadow: 0 4px 14px rgba(108, 155, 207, 0.30);
}

.send-btn:active:not(:disabled) {
  transform: scale(0.95);
}

.send-btn:disabled {
  background: #c8d0dc;
  cursor: not-allowed;
  opacity: 0.6;
}

/* ===== 响应式 - 移动端 ===== */
@media (max-width: 768px) {
  .mobile-header {
    display: flex;
  }

  .chat-page {
    padding-top: 52px;
  }

  .chat-sidebar {
    position: fixed;
    top: 52px;
    left: 0;
    bottom: 0;
    z-index: 210;
    width: 260px !important;
    min-width: 260px !important;
    transform: translateX(-100%);
    transition: transform 0.28s ease;
    box-shadow: 2px 0 12px rgba(0, 0, 0, 0.08);
  }

  .chat-sidebar.sidebar-mobile-open {
    transform: translateX(0);
  }

  .chat-main {
    width: 100%;
  }

  .message-area {
    padding: 16px;
  }

  .message-bubble {
    max-width: 90%;
  }

  .input-area {
    padding: 10px 12px 14px;
  }

  .chat-header {
    padding: 12px 16px;
  }

  .header-title {
    font-size: 15px;
  }
}
</style>
