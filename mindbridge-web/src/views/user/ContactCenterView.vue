<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from "vue";
import { useRouter } from "vue-router";
import { ChatLineRound, ArrowRight } from "@element-plus/icons-vue";
import { getMyCommunicationThreads } from "@/api/communication";
import type { CommunicationThread } from "@/api/communication";
import CommunicationChat from "@/components/communication/CommunicationChat.vue";

const router = useRouter();
const loading = ref(false);
const threads = ref<CommunicationThread[]>([]);
const selected = ref<CommunicationThread | null>(null);
const POLL_INTERVAL = 20000;
let pollTimer: ReturnType<typeof setInterval> | null = null;

const riskConfig: Record<string, { label: string; tag: string }> = {
  high: { label: "高风险", tag: "danger" },
  medium: { label: "中风险", tag: "warning" },
  low: { label: "低风险", tag: "info" },
};

const totalUnread = computed(() => threads.value.reduce((s, t) => s + (t.unreadCount || 0), 0));

function formatTime(value?: string): string {
  if (!value) return "";
  return value.replace("T", " ").slice(5, 16);
}

async function loadThreads(keepSelection = true) {
  try {
    const res = await getMyCommunicationThreads();
    if (res.code === 200 && Array.isArray(res.data)) {
      threads.value = res.data;
      if (keepSelection && selected.value) {
        const found = threads.value.find((t) => t.alertId === selected.value?.alertId);
        if (found) selected.value = found;
      }
    }
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false;
  }
}

function selectThread(thread: CommunicationThread) {
  selected.value = thread;
}

function openLatest() {
  const first = threads.value[0];
  if (first) selectThread(first);
}

onMounted(() => {
  loadThreads(false);
  pollTimer = setInterval(() => loadThreads(true), POLL_INTERVAL);
});

onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer);
});
</script>

<template>
  <div class="contact-page">
    <div class="page-head">
      <h2 class="page-title">疏导师沟通</h2>
      <p class="page-subtitle">与心理疏导师的一对一在线沟通</p>
      <el-badge v-if="totalUnread > 0" :value="totalUnread" type="danger" class="unread-badge">未读</el-badge>
    </div>

    <div class="contact-layout">
      <!-- 会话列表 -->
      <div class="thread-list" v-loading="loading">
        <div
          v-for="t in threads"
          :key="t.alertId"
          class="thread-item"
          :class="{ active: selected?.alertId === t.alertId }"
          @click="selectThread(t)"
        >
          <div class="thread-top">
            <span class="thread-name">{{ t.counselorName || "心理疏导师" }}</span>
            <el-tag v-if="t.riskLevel" :type="riskConfig[t.riskLevel]?.tag" size="small" effect="plain">
              {{ riskConfig[t.riskLevel]?.label }}
            </el-tag>
            <el-tag v-if="t.status === 'closed'" size="small" type="info" effect="plain">已结案</el-tag>
          </div>
          <div class="thread-preview">{{ t.lastMessagePreview || "开始沟通…" }}</div>
          <div class="thread-bottom">
            <span class="thread-time">{{ formatTime(t.lastTime) }}</span>
            <el-badge v-if="(t.unreadCount || 0) > 0" :value="t.unreadCount" type="danger" />
          </div>
        </div>
        <el-empty v-if="!loading && threads.length === 0" description="暂无疏导师消息">
          <template #description>
            <p>暂无疏导师消息</p>
            <p class="empty-hint">疏导师介入你的预警案例后，会在这里与你联系</p>
          </template>
        </el-empty>
      </div>

      <!-- 聊天区 -->
      <div class="chat-area">
        <div v-if="selected" class="feedback-entry">
          <el-button type="primary" plain @click="router.push({ path: '/user/feedback', query: { alertId: selected.alertId } })">
            查看或提交案例反馈
          </el-button>
        </div>
        <CommunicationChat
          v-if="selected"
          :key="selected.alertId"
          :alert-id="selected.alertId"
          :peer-name="selected.counselorName || '心理疏导师'"
          role="user"
          :can-send="selected.status !== 'closed'"
        />
        <div v-else class="chat-placeholder">
          <el-icon :size="44"><ChatLineRound /></el-icon>
          <h3>选择一条会话开始沟通</h3>
          <p>会话按预警案例组织，消息内容仅你与疏导师可见</p>
          <el-button v-if="threads.length" type="primary" text :icon="ArrowRight" @click="openLatest()">
            查看最新消息
          </el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.contact-page {
  max-width: 1180px;
  margin: 0 auto;
}

.page-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.page-title {
  font-size: 22px;
  font-weight: 700;
  color: var(--mb-text);
  margin: 0;
}

.page-subtitle {
  font-size: 14px;
  color: var(--mb-text-muted);
  margin: 0;
}

.unread-badge {
  margin-left: auto;
}

.contact-layout {
  display: flex;
  gap: 16px;
  height: calc(100vh - 200px);
  min-height: 520px;
}

.thread-list {
  width: 320px;
  flex-shrink: 0;
  background: #fff;
  border-radius: 12px;
  border: 1px solid rgba(47, 107, 98, 0.10);
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.03);
  overflow-y: auto;
  padding: 8px;
}

.thread-item {
  border-radius: 10px;
  padding: 12px;
  cursor: pointer;
  transition: background 0.2s;
  border: 1px solid transparent;
}

.thread-item:hover {
  background: #f7f9fc;
}

.thread-item.active {
  background: rgba(47, 107, 98, 0.08);
  border-color: rgba(47, 107, 98, 0.25);
}

.thread-top {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 6px;
}

.thread-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--mb-text);
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.thread-preview {
  font-size: 14px;
  color: var(--mb-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-bottom: 6px;
}

.thread-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.thread-time {
  font-size: 13px;
  color: #8a9691;
}

.feedback-entry {
  padding: 0 0 10px;
  text-align: right;
}

.chat-area {
  flex: 1;
  min-width: 0;
}

.chat-placeholder {
  height: 100%;
  min-height: 520px;
  background: #fff;
  border-radius: 12px;
  border: 1px solid rgba(47, 107, 98, 0.10);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--mb-text-muted);
  text-align: center;
}

.chat-placeholder h3 {
  color: var(--mb-text);
  margin: 14px 0 6px;
  font-size: 16px;
}

.chat-placeholder p {
  font-size: 14px;
  color: var(--mb-text-muted);
  margin: 0 0 14px;
}

.empty-hint {
  font-size: 13px !important;
  color: #8a9691 !important;
}

@media (max-width: 860px) {
  .contact-layout {
    flex-direction: column;
    height: auto;
  }

  .thread-list {
    width: 100%;
    max-height: 220px;
  }
}

/* Final visual pass */
.page-head { align-items: flex-end; padding-bottom: 16px; border-bottom: 1px solid var(--mb-border); }
.page-title { font-size: 24px; font-weight: 650; letter-spacing: -0.3px; }
.contact-layout { gap: 12px; }
.thread-list { border-color: var(--mb-border); background: var(--mb-card); box-shadow: none; }
.thread-item { border-radius: var(--mb-radius-sm); }
.thread-item:hover { background: var(--mb-surface-muted); }
.thread-item.active { border-color: var(--mb-primary); background: var(--mb-primary-soft); box-shadow: inset 3px 0 var(--mb-primary); }
.thread-time { color: var(--mb-text-muted); }
.chat-placeholder { border-color: var(--mb-border); background: var(--mb-card); }
</style>

