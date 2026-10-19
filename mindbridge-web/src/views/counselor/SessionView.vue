<script setup lang="ts">
import { ref, computed, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ArrowLeft, ChatLineRound, WarningFilled, Bell } from "@element-plus/icons-vue";
import { ElMessage } from "element-plus";
import { getAlertSession } from "@/api/counselor";
import CommunicationDrawer from "@/components/communication/CommunicationDrawer.vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import type { AlertSessionDetail, AlertMessage } from "@/api/counselor";

const route = useRoute();
const router = useRouter();

const loading = ref(false);
const detail = ref<AlertSessionDetail | null>(null);
const errorMsg = ref("");
const chatOpen = ref(false);

/** 风险等级配置 */
type StatusTone = "neutral" | "info" | "primary" | "success" | "warning" | "danger";
const riskConfig: Record<string, { label: string; tag: StatusTone }> = {
  high: { label: "高风险", tag: "danger" },
  medium: { label: "中风险", tag: "warning" },
  low: { label: "低风险", tag: "info" },
};

/** 状态配置 */
const statusConfig: Record<string, { label: string; tag: StatusTone }> = {
  pending: { label: "待处理", tag: "warning" },
  processing: { label: "处理中", tag: "primary" },
  closed: { label: "已结案", tag: "success" },
  ignored: { label: "已忽略", tag: "info" },
};

/** 风险关键词列表 */
const keywords = computed<string[]>(() => {
  const raw = detail.value?.riskKeywords ?? "";
  return raw.split(/[,，]/).map((s) => s.trim()).filter(Boolean);
});

/** 会话消息数 */
const messageCount = computed(() => detail.value?.messages?.length ?? 0);

/**
 * HTML 转义（防止 XSS）
 */
function escapeHtml(str: string): string {
  return str
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

/**
 * 将文本中的风险关键词用 <mark> 包裹（红色高亮），其余内容转义
 */
function highlightHtml(text: string, kws: string[]): string {
  let html = escapeHtml(text ?? "");
  if (!kws.length) return html;
  for (const kw of kws) {
    const safe = escapeHtml(kw);
    if (!safe) continue;
    html = html.split(safe).join(`<mark class="risk-kw">${safe}</mark>`);
  }
  return html;
}

/** 加载脱敏会话详情 */
async function load() {
  const idStr = route.params.id as string | undefined;
  if (!idStr) {
    detail.value = null;
    return;
  }
  const alertId = Number(idStr);
  if (Number.isNaN(alertId)) {
    errorMsg.value = "无效的预警 ID";
    return;
  }

  loading.value = true;
  errorMsg.value = "";
  try {
    const res = await getAlertSession(alertId);
    if (res.code === 200 && res.data) {
      detail.value = res.data;
    }
  } catch (err: unknown) {
    errorMsg.value = err instanceof Error && err.message
      ? err.message
      : "加载失败，请稍后重试";
  } finally {
    loading.value = false;
  }
}

/** 返回预警工作台 */
function goBack() {
  router.push("/counselor/home");
}

/** 发起在线沟通（打开实时沟通抽屉） */
function handleContact() {
  if (!detail.value) return;
  if (detail.value.status === "pending") {
    ElMessage.warning("该预警尚未接警，请先回到预警工作台接警后再发起沟通");
    return;
  }
  chatOpen.value = true;
}

/** 消息角色显示名 */
function roleLabel(msg: AlertMessage): string {
  return msg.role === "user" ? "来访者" : "AI 疏导师";
}

onMounted(load);
</script>

<template>
  <div class="session-page" v-loading="loading">
    <!-- 顶部栏 -->
    <div class="page-header">
      <el-button :icon="ArrowLeft" @click="goBack">返回工作台</el-button>
      <h2 class="page-title">脱敏会话查看</h2>
      <span class="page-subtitle">身份与联系方式已脱敏，正文敏感信息以 [已脱敏] 显示</span>
    </div>

    <!-- 无 ID 空状态 -->
    <el-card v-if="!detail && !errorMsg && !loading" shadow="never" class="empty-card">
      <el-icon :size="48" class="empty-icon"><ChatLineRound /></el-icon>
      <h3>请选择一条预警</h3>
      <p>在「预警工作台」中点击某条预警的「查看会话」按钮进入脱敏会话查看。</p>
      <el-button type="primary" @click="goBack">前往预警工作台</el-button>
    </el-card>

    <!-- 加载失败 -->
    <el-card v-else-if="errorMsg" shadow="never" class="empty-card">
      <el-icon :size="48" class="empty-icon error"><WarningFilled /></el-icon>
      <h3>加载失败</h3>
      <p>{{ errorMsg }}</p>
      <el-button @click="goBack">返回工作台</el-button>
    </el-card>

    <template v-else-if="detail">
      <!-- 预警信息卡 -->
      <div class="alert-card">
        <div class="alert-main">
          <div class="alert-left">
            <div class="user-code-label">来访者编号</div>
            <div class="user-code">{{ detail.userCode }}</div>
            <div class="alert-tags">
              <AppStatusBadge :tone="riskConfig[detail.riskLevel]?.tag">
                {{ riskConfig[detail.riskLevel]?.label ?? detail.riskLevel }}
              </AppStatusBadge>
              <AppStatusBadge :tone="statusConfig[detail.status]?.tag">
                {{ statusConfig[detail.status]?.label ?? detail.status }}
              </AppStatusBadge>
            </div>
          </div>
          <div class="alert-right">
            <div class="info-row">
              <span class="info-label">触发时间</span>
              <span>{{ detail.createTime ? detail.createTime.replace("T", " ") : "—" }}</span>
            </div>
            <div class="info-row">
              <span class="info-label">接警人</span>
              <span>{{ detail.counselorName || "未接警" }}</span>
            </div>
            <div class="info-row">
              <span class="info-label">判定依据</span>
              <span class="judge-basis">{{ detail.judgeBasis || "—" }}</span>
            </div>
            <div class="info-row" v-if="keywords.length">
              <span class="info-label">风险关键词</span>
              <span class="kw-list">
                <el-tag v-for="kw in keywords" :key="kw" type="danger" size="small" effect="light" class="kw-tag">
                  {{ kw }}
                </el-tag>
              </span>
            </div>
          </div>
        </div>
      </div>

      <!-- 会话信息 -->
      <div class="session-meta" v-if="detail.sessionId">
        <el-icon><Bell /></el-icon>
        <span>{{ detail.sessionTitle || "倾诉会话" }}</span>
        <el-divider direction="vertical" />
        <span>会话开始：{{ detail.sessionStartTime ? detail.sessionStartTime.replace("T", " ") : "—" }}</span>
        <el-divider direction="vertical" />
        <span>消息数：{{ messageCount }}</span>
      </div>

      <!-- 消息时间线 -->
      <div class="timeline" v-if="detail.messages && detail.messages.length">
        <div
          v-for="msg in detail.messages"
          :key="msg.id"
          class="msg-row"
          :class="msg.role === 'user' ? 'user' : 'assistant'"
        >
          <div class="msg-content">
            <div class="msg-label">
              <span>{{ roleLabel(msg) }}</span>
              <AppStatusBadge v-if="msg.isAlertTrigger" tone="danger" size="sm" class="trigger-badge">
                触发预警
              </AppStatusBadge>
            </div>
            <div class="bubble" :class="[msg.role, { trigger: msg.isAlertTrigger }]">
              <span v-html="highlightHtml(msg.content, keywords)" />
            </div>
            <div class="msg-time">{{ msg.createTime ? msg.createTime.replace("T", " ") : "" }}</div>
          </div>
        </div>
      </div>

      <!-- 无消息兜底 -->
      <el-card v-else shadow="never" class="empty-card">
        <el-icon :size="48" class="empty-icon"><WarningFilled /></el-icon>
        <h3>暂无对话上下文</h3>
        <p class="fallback-content">{{ detail.triggerContent || "该预警暂未关联到具体对话消息。" }}</p>
      </el-card>

      <!-- 操作区 -->
      <div class="action-bar">
        <el-button
          v-if="detail.status === 'processing'"
          type="primary"
          size="large"
          round
          @click="handleContact"
        >
          发起在线沟通
        </el-button>
        <AppStatusBadge v-else-if="detail.status === 'closed'" tone="neutral">该案例已结案</AppStatusBadge>
        <AppStatusBadge v-else tone="warning">接警后可发起在线沟通</AppStatusBadge>
      </div>

      <!-- 在线沟通抽屉 -->
      <CommunicationDrawer
        v-model="chatOpen"
        :alert-id="detail.alertId"
        :peer-name="detail.userCode"
        role="counselor"
        :can-send="detail.status === 'processing'"
      />
    </template>
  </div>
</template>

<style scoped>
.session-page {
  max-width: 960px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 18px;
}

.page-title {
  font-size: 20px;
  font-weight: 700;
  color: #1f2d2a;
  margin: 0;
}

.page-subtitle {
  font-size: 14px;
  color: #6b7973;
}

/* ===== 预警信息卡 ===== */
.alert-card {
  background: #fff;
  border-radius: 16px;
  padding: 20px 24px;
  border: 1px solid rgba(47, 107, 98, 0.10);
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
  margin-bottom: 14px;
}

.alert-main {
  display: flex;
  gap: 32px;
}

.alert-left {
  flex-shrink: 0;
  min-width: 180px;
}

.user-code-label {
  font-size: 13px;
  color: #6b7973;
  margin-bottom: 4px;
}

.user-code {
  font-size: 28px;
  font-weight: 700;
  color: #2f6b62;
  font-family: "Consolas", monospace;
  margin-bottom: 10px;
}

.alert-tags {
  display: flex;
  gap: 8px;
}

.alert-right {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.info-row {
  display: flex;
  gap: 10px;
  font-size: 14px;
  color: #1f2d2a;
}

.info-label {
  flex-shrink: 0;
  width: 64px;
  color: #6b7973;
}

.judge-basis {
  color: #4f5f59;
  line-height: 1.6;
}

.kw-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

/* ===== 会话信息 ===== */
.session-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  color: #4f5f59;
  background: rgba(47, 107, 98, 0.06);
  padding: 10px 16px;
  border-radius: 10px;
  margin-bottom: 14px;
}

/* ===== 消息时间线 ===== */
.timeline {
  display: flex;
  flex-direction: column;
  gap: 18px;
  background: #fff;
  border-radius: 16px;
  padding: 24px;
  border: 1px solid rgba(47, 107, 98, 0.08);
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.03);
  margin-bottom: 14px;
}

.msg-row {
  display: flex;
}

.msg-row.user {
  justify-content: flex-start;
}

.msg-row.assistant {
  justify-content: flex-end;
}

.msg-content {
  max-width: 76%;
  display: flex;
  flex-direction: column;
}

.msg-row.user .msg-content {
  align-items: flex-start;
}

.msg-row.assistant .msg-content {
  align-items: flex-end;
}

.msg-label {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: #6b7973;
  margin-bottom: 6px;
}

.bubble {
  padding: 10px 14px;
  font-size: 14px;
  line-height: 1.7;
  word-break: break-word;
  white-space: pre-wrap;
}

.bubble.user {
  background: #f7f9fc;
  color: #1f2d2a;
  border-radius: 2px 14px 14px 14px;
  border: 1px solid #e7ebe6;
}

.bubble.assistant {
  background: var(--mb-primary);
  color: #fff;
  border-radius: 14px 14px 2px 14px;
}

.bubble.trigger {
  border: 2px solid #b5443e;
  box-shadow: 0 0 0 2px rgba(181, 68, 62, 0.12);
}

.msg-time {
  font-size: 13px;
  color: #8a9691;
  margin-top: 4px;
}

/* ===== 风险关键词高亮 ===== */
:deep(.risk-kw) {
  color: #b5443e;
  font-weight: 700;
  background: rgba(181, 68, 62, 0.14);
  padding: 0 2px;
  border-radius: 3px;
}

.bubble.assistant :deep(.risk-kw) {
  background: rgba(255, 255, 255, 0.92);
}

/* ===== 空状态 / 兜底 ===== */
.empty-card {
  border-radius: 16px;
  border: 1px dashed rgba(47, 107, 98, 0.25);
  text-align: center;
  padding: 36px 24px;
  margin-bottom: 14px;
}

.empty-icon {
  color: #2f6b62;
  margin-bottom: 12px;
}

.empty-icon.error {
  color: #b5443e;
}

.empty-card h3 {
  font-size: 17px;
  color: #1f2d2a;
  margin: 0 0 8px;
}

.empty-card p {
  font-size: 14px;
  color: #6b7973;
  margin: 0 0 20px;
}

.fallback-content {
  color: #4f5f59 !important;
  background: #f7f9fc;
  padding: 12px 16px;
  border-radius: 10px;
  line-height: 1.7;
}

/* ===== 操作区 ===== */
.action-bar {
  display: flex;
  align-items: center;
  gap: 14px;
  justify-content: center;
  padding: 8px 0 16px;
}

.action-hint {
  font-size: 13px;
  color: #8a9691;
}

/* ===== 响应式 ===== */
@media (max-width: 768px) {
  .alert-main {
    flex-direction: column;
    gap: 16px;
  }

  .msg-content {
    max-width: 90%;
  }
}
</style>


