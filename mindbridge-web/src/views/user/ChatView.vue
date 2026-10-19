<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted, nextTick, watch } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  ChatDotRound,
  EditPen,
  Position,
  Expand,
  Fold,
  Close,
  ArrowDown,
  Check,
  Delete,
  WarningFilled,
} from "@element-plus/icons-vue";
import { useUserStore } from "@/stores/user";
import { useRoute } from "vue-router";
import * as chatApi from "@/api/chat";
import type { ChatSession, ChatMessage } from "@/api/chat";

const userStore = useUserStore();
const route = useRoute();

function showEmergency() {
  ElMessageBox.alert(
    `<div style="text-align:left;line-height:2">
      <p style="font-weight:600;color:#d95c5c;">如果你正处于危机中，请立即联系专业人员：</p>
      <p>全国心理援助热线：<strong>400-161-9995</strong></p>
      <p>北京心理危机研究与干预中心：<strong>010-82951332</strong></p>
      <p>生命热线：<strong>400-821-1215</strong></p>
      <p style="font-size: 14px;color:#6b7973;">如遇紧急危险，请立即拨打 120 或前往就近医院急诊。</p>
    </div>`,
    "紧急帮助",
    { dangerouslyUseHTMLString: true, confirmButtonText: "我知道了" }
  );
}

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
/** AI 当前打字机动画文字 */
const typingText = ref("");
/** 打字机动画定时器句柄 */
let typingTimer: number | null = null;
/** 倾听阶段是否已结束 */
const listeningDone = ref(false);
/** 是否显示满意度反馈 */
const showSatisfaction = ref(false);
/** 是否已提交满意度 */
const submittedSatisfaction = ref(false);
/** 会话是否已结束 */
const isSessionEnded = ref(false);

/** 当前选中的 AI 风格名称 */
const selectedStyle = ref(localStorage.getItem("mindbridge_ai_style") || "引导型倾听者");
/** AI 风格映射：中文名 -> 后端 styleKey */
const styleMap: Record<string, string> = {
  "引导型倾听者": "guided_listening",
  "认知行为疗法引导": "cbt_guide",
  "正念与放松引导": "mindfulness_guide",
  "解决方案聚焦": "solution_focused",
  "日常陪伴与共情": "daily_companion",
};

/** 风格说明映射 */
const styleDescMap: Record<string, string> = {
  "引导型倾听者": "共情+开放式提问，帮你梳理情绪",
  "认知行为疗法引导": "识别自动化思维与认知扭曲",
  "正念与放松引导": "关注呼吸与身体，缓解焦虑",
  "解决方案聚焦": "发掘资源，建立可行动的小目标",
  "日常陪伴与共情": "像朋友一样轻松温暖地聊天",
};

/** 风格切换动画触发 */
const styleSwitched = ref(false);

/** 切换 AI 风格 */
function switchStyle(styleName: string) {
  if (styleName === selectedStyle.value) return;
  selectedStyle.value = styleName;
  localStorage.setItem("mindbridge_ai_style", styleName);
  // 触发脉冲动画
  styleSwitched.value = true;
  setTimeout(() => { styleSwitched.value = false; }, 800);
}

/** 下拉菜单命令处理 */
function handleStyleCommand(styleName: string) {
  switchStyle(styleName);
  ElMessage.success(`已切换为「${styleName}」模式`);
}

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
  const name = userStore.username || "我";
  return name.charAt(0).toUpperCase();
});

/** 当前会话是否可发送消息 */
const canSend = computed(() => {
  // 允许在空白欢迎界面发送第一条消息（自动创建会话）
  const canSendWhenNoSession = currentSessionId.value === null && messages.value.length === 0;
  return (
    inputText.value.trim().length > 0 &&
    !isLoading.value &&
    !showSatisfaction.value &&
    !isSessionEnded.value &&
    (currentSessionId.value !== null || canSendWhenNoSession)
  );
});

/* ===== 相对时间格式化 ===== */
function formatRelativeTime(timestamp: string): string {
  if (!timestamp) return "";
  const now = Date.now();
  const t = new Date(timestamp).getTime();
  const diff = now - t;
  const seconds = Math.floor(diff / 1000);
  if (seconds < 60) return "刚刚";
  const minutes = Math.floor(seconds / 60);
  if (minutes < 60) return `${minutes}分钟前`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours}小时前`;
  const days = Math.floor(hours / 24);
  if (days < 7) return `${days}天前`;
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
    ElMessage.error("创建会话失败，请检查网络");
  }
}

/**
 * 删除（软删除）指定会话
 */
async function handleDeleteSession(sessionId: number) {
  try {
    await ElMessageBox.confirm(
      "确定要删除该对话吗？删除后可从「新建对话」重新开始。",
      "删除确认",
      {
        confirmButtonText: "确定删除",
        cancelButtonText: "取消",
        type: "warning",
      }
    );
  } catch {
    // 用户取消操作，不做任何处理
    return;
  }

  try {
    await chatApi.deleteSession(sessionId);
  } catch {
    ElMessage.error("删除失败，请检查网络");
    return;
  }

  // 从本地列表中移除
  const idx = sessions.value.findIndex((s) => s.id === sessionId);
  if (idx === -1) return;
  sessions.value.splice(idx, 1);

  // 如果删除的是当前会话，切换到其他或回到欢迎界面
  if (sessionId === currentSessionId.value) {
    if (sessions.value.length > 0) {
      await switchSession(sessions.value[0].id);
    } else {
      currentSessionId.value = null;
      messages.value = [];
      showSatisfaction.value = false;
      submittedSatisfaction.value = false;
      isSessionEnded.value = false;
    }
  }
}

/**
 * 发送消息
 */
async function handleSend() {
  if (!canSend.value) return;
  const content = inputText.value.trim();
  inputText.value = "";

  // 如果在空白欢迎界面发送，先创建新会话
  if (currentSessionId.value === null) {
    try {
      const res = await chatApi.newSession();
      if (res.code === 200 && res.data) {
        const session = res.data;
        sessions.value.unshift(session);
        currentSessionId.value = session.id;
      } else {
        ElMessage.error("创建会话失败，请稍后重试");
        return;
      }
    } catch {
      ElMessage.error("创建会话失败，请检查网络");
      return;
    }
  }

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
    if (session.title === "新的疏导对话" || !session.title) {
      session.title = content.length > 20 ? content.slice(0, 20) + "..." : content;
    }
    session.messageCount = (session.messageCount || 0) + 1;
  }

  // 调用后端流式 API（直接 fetch + ReadableStream）
  isLoading.value = true;
  typingText.value = "";
  listeningDone.value = false;

  const listeningStart = Date.now();
  const listeningDelay = 800;
  let fullText = "";
  let hasReceivedDelta = false;
  let streamAborted = false;

  const token = localStorage.getItem("token");
  // 走 Vite 代理（/api -> 后端），与 api/index.ts 保持一致；也可用环境变量 VITE_API_BASE_URL 覆盖
  const BASE_URL = (import.meta.env.VITE_API_BASE_URL as string | undefined) || "";
  const abortController = new AbortController();

  // 15 分钟兜底超时；服务端会持续发送心跳，避免 AI 思考期间被误判为空闲连接
  const STREAM_TIMEOUT_MS = 15 * 60_000;
  const streamTimeout = setTimeout(() => {
    streamAborted = true;
    abortController.abort();
    console.error("[Chat] 流式请求超时 15min");
  }, STREAM_TIMEOUT_MS);

  /** 统一结束加载状态 */
  const finishLoading = () => {
    isLoading.value = false;
    if (typingTimer !== null) {
      clearTimeout(typingTimer);
      typingTimer = null;
    }
  };

  fetch(BASE_URL + "/api/chat/send-stream", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "text/event-stream",
      "Cache-Control": "no-cache",
      Authorization: "Bearer " + (token || ""),
    },
    body: JSON.stringify({
      sessionId: currentSessionId.value,
      content: content,
      styleKey: styleMap[selectedStyle.value],
    }),
    signal: abortController.signal,
  })
    .then(async (response) => {

      if (!response.ok) {
        const errText = await response.text().catch(() => "");
        throw new Error("HTTP " + response.status + ": " + errText);
      }

      if (!response.body) {
        throw new Error("无法读取响应流，请重试");
      }
      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = "";

      try {
        while (true) {
          if (streamAborted) break;

          const { done, value } = await reader.read();
          if (done) break;

          buffer += decoder.decode(value, { stream: true });

          // 按换行分割 SSE 事件
          const parts = buffer.split("\n");
          buffer = parts.pop() || "";

          for (const line of parts) {
            const trimmed = line.trim();
            if (!trimmed) continue;

            const dataPrefix = "data:";
            if (!trimmed.startsWith(dataPrefix)) continue;
            const raw = trimmed.substring(dataPrefix.length).trim();

            // ---- 命令事件 ----
            if (raw === "[DONE]") {
              listeningDone.value = true;
              if (fullText.length > 0) {
                messages.value.push({
                  id: Date.now(),
                  sessionId: currentSessionId.value,
                  role: "ai",
                  content: fullText,
                  timestamp: new Date().toISOString(),
                });
              }
              typingText.value = "";
              fullText = "";
              hasReceivedDelta = false;
              clearTimeout(streamTimeout);
              finishLoading();
              nextTick(() => scrollToBottom(true));
              // 正常结束后主动释放响应流，避免后续请求受前一连接影响。
              try {
                await reader.cancel();
              } catch {
                // 服务端可能已经关闭连接，可安全忽略。
              }
              return;
            }

            if (raw.startsWith("[ERROR]")) {
              // 后端返回错误：提取信息并停止读取
              const errMsg = raw.substring(7).trim() || "服务器错误";
              throw new Error(errMsg);
            }

            // ---- 增量 token ----
            try {
              const parsed = JSON.parse(raw);
              if (parsed.delta) {
                if (!hasReceivedDelta) {
                  hasReceivedDelta = true;
                  listeningDone.value = true;
                  typingText.value = "";
                  if (typingTimer !== null) {
                    clearTimeout(typingTimer);
                    typingTimer = null;
                  }
                }
                fullText += parsed.delta;
                typingText.value += parsed.delta;
                scrollToBottom(false);
              }
            } catch {
              // 非 JSON 行：raw 即内容，直接追加（后端发送的是逐字原始字符）
              if (raw.length > 0) {
                if (!hasReceivedDelta) {
                  hasReceivedDelta = true;
                  listeningDone.value = true;
                  typingText.value = "";
                  if (typingTimer !== null) {
                    clearTimeout(typingTimer);
                    typingTimer = null;
                  }
                }
                fullText += raw;
                typingText.value += raw;
                scrollToBottom(false);
              }
            }
          }
        }
      } catch (readErr) {
        // ReadableStream 读取异常（连接中断等）：超时场景直接上抛，其余提示“连接中断”
        if (!streamAborted && readErr instanceof Error && readErr.name !== "AbortError") {
          console.error("[Chat] 流式读取中断:", readErr);
          throw new Error("连接中断，请重试");
        }
        throw readErr;
      }

      // 流在没有 [DONE]/[ERROR] 的情况下关闭
      if (!streamAborted) {
        throw new Error("连接意外中断");
      }
    })
    .catch((err) => {
      clearTimeout(streamTimeout);

      if (streamAborted) {
        ElMessage.error("请求超时，请稍后重试");
      } else if (err.name === "AbortError") {
        // 主动取消（非超时），静默处理
        return;
      } else {
        console.error("[Chat] 流式请求异常:", err);
        ElMessage.error("流式请求失败: " + (err.message || "网络错误"));
      }

      listeningDone.value = true;
      typingText.value = "";
      finishLoading();

      // 已有部分内容则保留（避免已生成的内容丢失）
      if (fullText.length > 0 && !streamAborted && err.name !== "AbortError") {
        messages.value.push({
          id: Date.now(),
          sessionId: currentSessionId.value,
          role: "ai",
          content: fullText,
          timestamp: new Date().toISOString(),
        });
      }
      fullText = "";
      hasReceivedDelta = false;
      nextTick(() => scrollToBottom(true));
    })
    .finally(() => {
      // 兜底：任何路径都确保结束加载状态
      clearTimeout(streamTimeout);
      finishLoading();
    });

  // 兜底倾听定时器
  const elapsed = Date.now() - listeningStart;
  const remainingDelay = Math.max(0, listeningDelay - elapsed);
  if (!hasReceivedDelta) {
    typingTimer = window.setTimeout(() => {
      if (!hasReceivedDelta) {
        listeningDone.value = true;
      }
      typingTimer = null;
    }, remainingDelay);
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
    ElMessage.success("感谢您的反馈！");
  } catch {
    ElMessage.success("感谢您的反馈！");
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
    // 获取会话列表，展示在左侧（不自动打开任何会话）
    const res = await chatApi.getSessions();
    if (res.code === 200 && res.data) {
      sessions.value = res.data;

      // 如果 URL 中有 sessionId 参数，尝试跳转到指定的会话
      const targetSessionId = route.query.sessionId;
      if (targetSessionId) {
        const sessionId = Number(targetSessionId);
        if (Number.isFinite(sessionId) && sessionId > 0) {
          const found = sessions.value.find((s) => s.id === sessionId);
          if (found) {
            // 延迟一帧以确保 DOM 就绪后加载消息
            await nextTick();
            await switchSession(sessionId);
          } else {
            ElMessage.warning("该会话已不存在或已被删除");
          }
        }
      }
    }
  } catch {
    // 获取列表失败时保留空状态（显示欢迎引导语）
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
  if (typingTimer !== null) {
    clearTimeout(typingTimer);
    clearInterval(typingTimer);
    typingTimer = null;
  }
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
      <span class="mobile-title">{{ currentSession?.title || "新的疏导对话" }}</span>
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
          <span>新建对话</span>
        </button>
      </div>

      <!-- 会话列表 -->
      <div class="session-list">
        <!-- 空状态 -->
        <div v-if="sessions.length === 0" class="empty-state">
          <el-icon :size="40" color="#c8d0dc"><ChatDotRound /></el-icon>
          <p>暂无对话记录</p>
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
            <div class="session-title">{{ session.title || "新的疏导对话" }}</div>
            <div class="session-preview">{{ session.lastMessage || "暂无消息" }}</div>
          </div>
          <button
            class="session-delete-btn"
            title="删除对话"
            @click.stop="handleDeleteSession(session.id)"
          >
            <el-icon :size="14"><Delete /></el-icon>
          </button>
        </div>
      </div>
    </aside>

    <!-- ===== 右侧：对话主区域 ===== -->
    <div class="chat-main">
      <!-- 加载中 -->
      <div v-if="pageLoading" class="loading-overlay">
        <div class="loading-spinner" />
        <span>正在加载...</span>
      </div>

      <template v-else>
        <!-- 顶部状态栏 -->
        <div class="chat-header">
          <div class="header-left">
            <el-icon :size="20" color="#2f6b62"><ChatDotRound /></el-icon>
            <span class="header-title">
              {{ currentSession?.title || "新的疏导对话" }}
            </span>
          </div>

          <div class="header-right">
            <!-- AI 风格选择器 -->
            <el-dropdown trigger="click" @command="handleStyleCommand" class="style-dropdown">
              <button class="style-select-btn" :class="{ 'style-switched': styleSwitched }">
                <svg width="16" height="16" viewBox="0 0 16 16" fill="none" style="margin-right:6px;flex-shrink:0">
                  <circle cx="8" cy="5" r="3" fill="#2f6b62" opacity="0.3"/>
                  <circle cx="5" cy="11" r="2" fill="#4f7f65" opacity="0.3"/>
                  <circle cx="11" cy="11" r="2" fill="#2f6b62" opacity="0.3"/>
                </svg>
                <span class="style-select-text">{{ selectedStyle }}</span>
                <el-icon :size="14" style="margin-left:4px;color:#8a9691"><ArrowDown /></el-icon>
              </button>
              <template #dropdown>
                <el-dropdown-menu class="style-menu">
                  <el-dropdown-item
                    v-for="(styleKey, styleName) in styleMap"
                    :key="styleName"
                    :command="styleName"
                    :class="{ 'style-item-active': selectedStyle === styleName }"
                  >
                    <div class="style-item-inner">
                      <div class="style-item-title">{{ styleName }}</div>
                      <div class="style-item-desc">{{ styleDescMap[styleName] }}</div>
                    </div>
                    <el-icon v-if="selectedStyle === styleName" :size="16" color="#2f6b62"><Check /></el-icon>
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>

            <!-- 结束会话按钮 -->
            <button
              v-if="currentSessionId && !showSatisfaction && !isSessionEnded"
              class="end-session-btn"
              @click="endCurrentSession"
            >
              <el-icon :size="16"><Close /></el-icon>
              结束会话
            </button>
          </div>
        </div>

        <div class="chat-safety-tip">
          <el-icon :size="16"><WarningFilled /></el-icon>
          <span>如果此刻有伤害自己的想法，请立即寻求专业帮助。</span>
          <button type="button" @click="showEmergency">查看援助方式</button>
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
                <circle cx="28" cy="28" r="26" fill="#2f6b62" opacity="0.10" />
                <circle cx="28" cy="28" r="18" fill="#4f7f65" opacity="0.15" />
                <path d="M28 16 L28 24 M28 32 L28 40 M18 28 L24 28 M32 28 L38 28"
                  stroke="#2f6b62" stroke-width="2" stroke-linecap="round" opacity="0.5" />
                <circle cx="28" cy="28" r="5" fill="#2f6b62" opacity="0.6" />
              </svg>
            </div>
            <h3>开始你的疏导对话</h3>
            <p>无论你正在经历什么，我都在这里倾听。</p>
            <p class="greeting-hint">在下方输入你想说的话，开始对话吧</p>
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
                <el-icon v-else :size="20" color="#2f6b62"><ChatDotRound /></el-icon>
              </div>

              <!-- 消息正文 -->
              <div class="msg-content">
                <div class="msg-text">{{ msg.content }}</div>
                <div class="msg-time">{{ formatRelativeTime(msg.timestamp) }}</div>
              </div>
            </div>
          </div>

          <!-- 倾听 / 打字机状态 -->
          <div v-if="isLoading" class="message-wrapper ai">
            <div class="message-bubble">
              <div class="msg-avatar ai">
                <el-icon :size="20" color="#2f6b62"><ChatDotRound /></el-icon>
              </div>
              <div class="msg-content">
                <div v-if="!listeningDone" class="listening-hint">
                  小桥正在倾听...
                </div>
                <div v-else class="typing-text">
                  {{ typingText }}
                  <span class="typing-cursor"></span>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- 满意度反馈 -->
        <div v-if="showSatisfaction" class="satisfaction-bar">
          <span class="satisfaction-label">本次对话是否对您有帮助？</span>
          <div class="satisfaction-buttons">
            <button
              class="sat-btn"
              :class="{ submitted: submittedSatisfaction }"
              :disabled="submittedSatisfaction"
              @click="handleSatisfaction('helpful')"
            >
              有帮助 😊
            </button>
            <button
              class="sat-btn"
              :class="{ submitted: submittedSatisfaction }"
              :disabled="submittedSatisfaction"
              @click="handleSatisfaction('neutral')"
            >
              一般 😐
            </button>
            <button
              class="sat-btn"
              :class="{ submitted: submittedSatisfaction }"
              :disabled="submittedSatisfaction"
              @click="handleSatisfaction('unhelpful')"
            >
              无帮助 😞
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
              placeholder="请输入您的问题"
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
  background: var(--mb-bg);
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
  border-bottom: 1px solid rgba(47, 107, 98, 0.10);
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
  color: #4f5f59;
  cursor: pointer;
  flex-shrink: 0;
  transition: background 0.2s;
}

.mobile-menu-btn:hover {
  background: rgba(47, 107, 98, 0.08);
  color: #2f6b62;
}

.mobile-title {
  font-size: 16px;
  font-weight: 600;
  color: #1f2d2a;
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
  border-right: 1px solid rgba(47, 107, 98, 0.08);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  transition: width 0.28s ease;
}

.sidebar-header {
  padding: 16px;
  border-bottom: 1px solid #e7ebe6;
}

.new-chat-btn {
  width: 100%;
  height: 42px;
  border: none;
  border-radius: 21px;
  background: var(--mb-primary);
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
  box-shadow: 0 4px 14px rgba(47, 107, 98, 0.30);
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
  background: #b8c2bd;
  border-radius: 2px;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 48px 20px;
  color: #6b7973;
  font-size: 14px;
  gap: 12px;
}

.empty-state p {
  margin: 0;
  color: #8a9691;
}

.session-item {
  position: relative;
  padding: 12px 14px;
  border-radius: 10px;
  cursor: pointer;
  transition: all 0.2s ease;
  margin-bottom: 2px;
}

.session-item:hover {
  background: #f7f4ed;
}

.session-item.active {
  background: #f7f4ed;
}

.session-delete-btn {
  position: absolute;
  top: 50%;
  right: 6px;
  transform: translateY(-50%);
  width: 26px;
  height: 26px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: #c0c8d0;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  opacity: 0;
  transition: opacity 0.2s ease, background 0.2s ease, color 0.2s ease;
  flex-shrink: 0;
  padding: 0;
}

.session-item:hover .session-delete-btn {
  opacity: 1;
}

.session-delete-btn:hover {
  background: rgba(181, 68, 62, 0.10);
  color: #b5443e;
}

.session-info {
  overflow: hidden;
}

.session-title {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d2a;
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-item.active .session-title {
  color: #2f6b62;
}

.session-preview {
  font-size: 13px;
  color: #6b7973;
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
  color: #6b7973;
  font-size: 14px;
}

.loading-spinner {
  width: 32px;
  height: 32px;
  border: 3px solid #dfe4de;
  border-top-color: #2f6b62;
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
  border-bottom: 1px solid rgba(47, 107, 98, 0.08);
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
  color: #1f2d2a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* ===== 风格选择器 ===== */
.header-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.style-select-btn {
  display: flex;
  align-items: center;
  padding: 6px 14px;
  border: 1px solid #b8c2bd;
  border-radius: 20px;
  background: #fff;
  color: #4f5f59;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.2s ease;
  white-space: nowrap;
}

.style-select-btn:hover {
  border-color: #2f6b62;
  color: #2f6b62;
  background: #f7f4ed;
}

.style-select-btn.style-switched {
  animation: stylePulse 0.8s ease;
}

@keyframes stylePulse {
  0% { border-color: #b8c2bd; transform: scale(1); }
  30% { border-color: #2f6b62; transform: scale(1.04); box-shadow: 0 0 8px rgba(47, 107, 98,0.25); }
  100% { border-color: #b8c2bd; transform: scale(1); }
}

.style-select-text {
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.style-menu {
  border-radius: 12px;
  padding: 6px;
}

.style-menu :deep(.el-dropdown-menu__item) {
  padding: 10px 12px;
  border-radius: 8px;
  margin: 2px 0;
  white-space: normal;
  height: auto;
  line-height: 1.4;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.style-item-active {
  background: rgba(47, 107, 98, 0.08);
}

.style-item-inner {
  display: flex;
  flex-direction: column;
}

.style-item-title {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d2a;
}

.style-item-desc {
  font-size: 13px;
  color: #8a9691;
  margin-top: 2px;
}

.end-session-btn {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 8px 16px;
  border: 1px solid #dfe4de;
  border-radius: 20px;
  background: #fffdf9;
  color: #6b7973;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.2s;
  flex-shrink: 0;
}

.end-session-btn:hover {
  border-color: #b5443e;
  color: #b5443e;
  background: #fbf2ed;
}

/* ===== 对话消息区 ===== */
.message-area {
  flex: 1;
  overflow-y: auto;
  padding: 20px 24px;
  background: var(--mb-surface-muted);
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
  color: #1f2d2a;
  margin: 0 0 8px;
}

.message-greeting p {
  font-size: 14px;
  color: #6b7973;
  margin: 0;
  line-height: 1.8;
}

.greeting-hint {
  margin-top: 12px !important;
  font-size: 14px !important;
  color: #6b7973 !important;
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
  font-size: 13px;
  color: #4f7f65;
  background: rgba(79, 127, 101, 0.10);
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
  background: var(--mb-primary);
}

.message-wrapper.ai .msg-avatar {
  background: rgba(47, 107, 98, 0.10);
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
  color: #1f2d2a;
  word-break: break-word;
  white-space: pre-wrap;
}

/* 用户气泡样式 */
.message-wrapper.user .msg-text {
  background: #dfeae5;
  border-radius: 16px 16px 4px 16px;
}

/* AI 气泡样式 */
.message-wrapper.ai .msg-text {
  background: #f5f5f5;
  border-radius: 16px 16px 16px 4px;
}

.msg-time {
  font-size: 13px;
  color: #8a9691;
  margin-top: 4px;
  padding: 0 4px;
}

.message-wrapper.user .msg-time {
  text-align: right;
}

.message-wrapper.ai .msg-time {
  text-align: left;
}

/* ===== 倾听 / 打字机状态 ===== */
.listening-hint {
  font-size: 14px;
  color: #2f6b62;
  padding: 10px 16px;
  animation: listeningPulse 1.5s ease-in-out infinite;
}

@keyframes listeningPulse {
  0%, 100% { opacity: 0.6; }
  50% { opacity: 1; }
}

.typing-text {
  padding: 12px 16px;
  font-size: 15px;
  line-height: 1.7;
  color: #1f2d2a;
  word-break: break-word;
  white-space: pre-wrap;
  background: #f5f5f5;
  border-radius: 16px 16px 16px 4px;
}

.typing-cursor {
  display: inline-block;
  width: 2px;
  height: 1em;
  background: #2f6b62;
  margin-left: 1px;
  vertical-align: text-bottom;
  animation: cursorBlink 0.8s step-end infinite;
}

@keyframes cursorBlink {
  50% { opacity: 0; }
}

/* ===== 满意度反馈 ===== */
.satisfaction-bar {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 14px 20px;
  background: #fff;
  border-top: 1px solid #e7ebe6;
  flex-shrink: 0;
}

.satisfaction-label {
  font-size: 14px;
  color: #4f5f59;
  font-weight: 500;
}

.satisfaction-buttons {
  display: flex;
  gap: 10px;
}

.sat-btn {
  padding: 8px 18px;
  border: 1px solid #dfe4de;
  border-radius: 20px;
  background: #fffdf9;
  color: #4f5f59;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.sat-btn:hover:not(:disabled) {
  border-color: #2f6b62;
  color: #2f6b62;
  background: #f0f6fc;
}

.sat-btn:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.sat-btn.submitted {
  border-color: #c8d0dc;
  background: #e7ebe6;
  color: #8a9691;
}

/* ===== 底部输入区 ===== */
.input-area {
  background: #fff;
  border-top: 1px solid #e7ebe6;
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
  border: 1px solid #dfe4de;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  font-family: inherit;
  color: #1f2d2a;
  background: #fffdf9;
  resize: none;
  outline: none;
  transition: border-color 0.2s, box-shadow 0.2s;
  min-height: 48px;
  max-height: 120px;
}

.chat-input:focus {
  border-color: #2f6b62;
  box-shadow: 0 0 0 2px rgba(47, 107, 98, 0.12);
  background: #fff;
}

.chat-input::placeholder {
  color: #8a9691;
}

.chat-input:disabled {
  background: #f7f4ed;
  color: #c0c8d0;
  cursor: not-allowed;
}

.send-btn {
  width: 44px;
  height: 44px;
  border: none;
  border-radius: 50%;
  background: var(--mb-primary);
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
  box-shadow: 0 4px 14px rgba(47, 107, 98, 0.30);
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

  /* 移动端删除按钮始终可见 */
  .session-delete-btn {
    opacity: 1;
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

.chat-safety-tip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 16px;
  color: #9a645d;
  background: #fff7f5;
  border-bottom: 1px solid rgba(217, 92, 92, 0.16);
  font-size: 13px;
}

.chat-safety-tip button {
  margin-left: auto;
  padding: 3px 9px;
  border: 1px solid rgba(217, 92, 92, 0.28);
  border-radius: 999px;
  color: var(--mb-danger);
  background: #fff;
  cursor: pointer;
}

.chat-safety-tip button:hover {
  background: rgba(217, 92, 92, 0.06);
}

@media (max-width: 768px) {
  .chat-safety-tip {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .chat-safety-tip button {
    margin-left: 24px;
  }
}
/* Final visual pass */
.chat-page { border: 1px solid var(--mb-border); border-radius: var(--mb-radius-lg); background: var(--mb-bg); font-family: var(--el-font-family); }
.mobile-header { border-bottom-color: var(--mb-border); box-shadow: none; }
.mobile-overlay { background: rgba(23, 58, 53, 0.32); }
.chat-sidebar { width: 248px; min-width: 248px; border-right-color: var(--mb-border); background: var(--mb-card); }
.sidebar-header { border-bottom-color: var(--mb-border); }
.new-chat-btn { height: 40px; border-radius: var(--mb-radius-sm); letter-spacing: 0; }
.new-chat-btn:hover { transform: none; box-shadow: none; background: var(--mb-primary-dark); opacity: 1; }
.session-item { border-radius: var(--mb-radius-sm); }
.session-item.active { background: var(--mb-primary-soft); box-shadow: inset 3px 0 var(--mb-primary); }
.session-delete-btn { border-radius: 6px; }
.chat-header { border-bottom-color: var(--mb-border); box-shadow: none; }
.style-select-btn { border-radius: var(--mb-radius-sm); }
.style-select-btn.style-switched { animation: none; }
.end-session-btn { border-radius: var(--mb-radius-sm); background: var(--mb-card); }
.message-area { background: var(--mb-bg); }
.emotion-tag { border-radius: 4px; }
.message-wrapper.user .msg-avatar, .message-wrapper.ai .msg-avatar { border-radius: 8px; }
.message-wrapper.user .msg-text { border-radius: 12px 12px 4px 12px; background: var(--mb-primary-soft); }
.message-wrapper.ai .msg-text, .typing-text { border: 1px solid var(--mb-border); border-radius: 12px 12px 12px 4px; background: var(--mb-card); }
.satisfaction-bar, .input-area { border-top-color: var(--mb-border); background: var(--mb-card); }
.sat-btn { border-radius: var(--mb-radius-sm); background: var(--mb-card); }
.sat-btn:hover:not(:disabled) { background: var(--mb-primary-soft); }
.chat-input { border-radius: 8px; background: var(--mb-card); }
.chat-input:focus { background: var(--mb-card); box-shadow: 0 0 0 2px rgba(47, 107, 98, 0.18); }
.send-btn { border-radius: 8px; }
.send-btn:hover:not(:disabled) { transform: none; box-shadow: none; background: var(--mb-primary-dark); }
.send-btn:active:not(:disabled) { transform: none; }
.chat-safety-tip { background: #fbf2ed; border-bottom-color: #ead6cc; }
.chat-safety-tip button { border-radius: 5px; }
@media (max-width: 768px) { .chat-page { border: 0; border-radius: 0; } .chat-sidebar { width: 248px !important; min-width: 248px !important; } }
</style>
