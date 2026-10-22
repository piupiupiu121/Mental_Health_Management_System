<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { ChatLineRound, Document, Refresh, User } from "@element-plus/icons-vue";
import AppButton from "@/components/common/AppButton.vue";
import AppEmptyState from "@/components/common/AppEmptyState.vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import CounselorTransferDialog from "@/components/counselor/CounselorTransferDialog.vue";
import { claimAlert, getAlertList, getAlertSession, submitAlertQualityFeedback } from "@/api/counselor";
import type { AlertItem, AlertSessionDetail } from "@/api/counselor";
import { addFollowUp, closeCase, completeReturnVisit, getFollowUpRecords, getMyCases } from "@/api/followup";
import { counselorAlertRevision } from "@/utils/alertRealtime";
import { RISK_INTENT_OPTIONS, riskIntentLabel, riskIntentTone } from "@/utils/riskIntent";
import type { FollowUpCase, FollowUpRecord } from "@/api/followup";

type QueueStatus = "all" | "pending" | "processing" | "closed" | "ignored";
type RiskFilter = "" | "high" | "medium" | "low";
type FollowUpAction = "FOLLOW_UP" | "RETURN_VISIT" | "CLOSE";
type StatusTone = "neutral" | "info" | "primary" | "success" | "warning" | "danger";

interface TimelineEntry {
  key: string;
  type: "alert" | "emotion" | "user" | "assistant" | "followup" | "close";
  label: string;
  content: string;
  time: string;
  tone: StatusTone;
}

const router = useRouter();
const queueLoading = ref(false);
const detailLoading = ref(false);
const submitting = ref(false);
const claiming = ref(false);
const loadError = ref("");
let queueTimer: ReturnType<typeof setInterval> | null = null;
const alerts = ref<AlertItem[]>([]);
const followUpCases = ref<Record<number, FollowUpCase>>({});
const selectedId = ref<number | null>(null);
const detail = ref<AlertSessionDetail | null>(null);
const followUpRecords = ref<FollowUpRecord[]>([]);
const activeStatus = ref<QueueStatus>("all");
const riskFilter = ref<RiskFilter>("");
const sourceFilter = ref<"all" | "chat" | "emotion_checkin">("all");
const keyword = ref("");
const followUpText = ref("");
const remindAt = ref("");
const followUpAction = ref<FollowUpAction>("FOLLOW_UP");
const transferVisible = ref(false);
const transferAlertId = ref<number>();
const transferUserCode = ref("");
const feedbackVisible = ref(false);
const feedbackSubmitting = ref(false);
const feedbackType = ref<"false_positive" | "confirmed">("false_positive");
const correctedIntent = ref("");
const correctedRiskLevel = ref<"high" | "medium" | "low" | "none" | "">("");
const feedbackReason = ref("");

const riskConfig: Record<string, { label: string; tone: StatusTone }> = {
  high: { label: "高风险", tone: "danger" },
  medium: { label: "中风险", tone: "warning" },
  low: { label: "低风险", tone: "info" },
};

const statusConfig: Record<string, { label: string; tone: StatusTone }> = {
  pending: { label: "待处理", tone: "warning" },
  processing: { label: "处理中", tone: "primary" },
  closed: { label: "已结案", tone: "success" },
  ignored: { label: "已忽略", tone: "neutral" },
};

const followUpActionConfig: Record<FollowUpAction, { label: string; description: string }> = {
  FOLLOW_UP: { label: "记录跟进", description: "记录这次沟通、判断或下一步安排" },
  RETURN_VISIT: { label: "完成回访", description: "记录本次回访结果" },
  CLOSE: { label: "结束案例", description: "说明结案原因和后续建议" },
};

const selectedAlert = computed(() => alerts.value.find((item) => item.id === selectedId.value) || null);
const selectedFollowUp = computed(() => (selectedId.value ? followUpCases.value[selectedId.value] : undefined));

const filteredQueue = computed(() => {
  const normalizedKeyword = keyword.value.trim().toLowerCase();
  return [...alerts.value]
    .filter((item) => activeStatus.value === "all" || item.status === activeStatus.value)
    .filter((item) => !riskFilter.value || item.riskLevel === riskFilter.value)
    .filter((item) => sourceFilter.value === 'all' || item.sourceType === sourceFilter.value)
    .filter((item) => {
      if (!normalizedKeyword) return true;
      return [item.userCode, item.triggerContent, item.riskKeywords]
        .filter(Boolean)
        .some((value) => value.toLowerCase().includes(normalizedKeyword));
    })
    .sort((a, b) => {
      const riskScore = { high: 3, medium: 2, low: 1 };
      const statusScore = { pending: 4, processing: 3, closed: 1, ignored: 0 };
      return (
        riskScore[b.riskLevel] - riskScore[a.riskLevel] ||
        statusScore[b.status] - statusScore[a.status] ||
        new Date(b.createTime).getTime() - new Date(a.createTime).getTime()
      );
    });
});

const queueSummary = computed(() => ({
  all: alerts.value.length,
  pending: alerts.value.filter((item) => item.status === "pending").length,
  processing: alerts.value.filter((item) => item.status === "processing").length,
  closed: alerts.value.filter((item) => item.status === "closed").length,
  ignored: alerts.value.filter((item) => item.status === "ignored").length,
}));

const canAddFollowUp = computed(() => detail.value?.status === "processing");
const composerHint = computed(() => {
  if (!detail.value) return "选择一个案例后可记录跟进。";
  if (detail.value.status === "pending") return "先接警，案例才会进入你的处理队列。";
  if (detail.value.status === "closed") return "案例已结案，仍可查看历史记录。";
  if (detail.value.status === "ignored") return "案例已忽略，不能再新增跟进。";
  return "";
});

const timelineItems = computed<TimelineEntry[]>(() => {
  if (!detail.value) return [];
  const items: TimelineEntry[] = [
    {
      key: `alert-${detail.value.alertId}`,
      type: "alert",
      label: "风险预警触发",
      content: detail.value.triggerContent || "系统识别到需要关注的表达。",
      time: detail.value.createTime,
      tone: riskConfig[detail.value.riskLevel]?.tone || "warning",
    },
  ];

  if (detail.value.emotionContext) {
    const emotion = detail.value.emotionContext;
    items.push({
      key: `emotion-${emotion.checkinId}`,
      type: "emotion",
      label: "情绪打卡记录",
      content: `情绪：${emotionLabel(emotion.emotionType)}；强度：${emotion.intensity}/5`
        + (emotion.tags ? `；标签：${emotion.tags}` : "")
        + (emotion.diaryText ? `；记录：${emotion.diaryText}` : ""),
      time: emotion.checkinTime,
      tone: riskConfig[detail.value.riskLevel]?.tone || "warning",
    });
  }

  detail.value.messages.forEach((message) => {
    items.push({
      key: `message-${message.id}`,
      type: message.role === "user" ? "user" : "assistant",
      label: message.role === "user" ? "来访者表达" : "AI 回应",
      content: message.content,
      time: message.createTime,
      tone: message.isAlertTrigger ? "danger" : "neutral",
    });
  });

  followUpRecords.value.forEach((record) => {
    items.push({
      key: `followup-${record.id}`,
      type: record.actionType === "CLOSE" ? "close" : "followup",
      label: actionLabel(record.actionType),
      content: record.content || (record.referralResource ? `转介资源：${record.referralResource}` : "已记录处理动作。"),
      time: record.createTime || "",
      tone: record.actionType === "ESCALATION" ? "warning" : record.actionType === "CLOSE" ? "success" : "primary",
    });
  });

  return items.sort((a, b) => new Date(a.time).getTime() - new Date(b.time).getTime());
});

function emotionLabel(type?: string) {
  const labels: Record<string, string> = {
    happy: "快乐",
    calm: "平静",
    sad: "难过",
    anxious: "焦虑",
    angry: "生气",
    tired: "疲惫",
  };
  return labels[type || ""] || type || "未记录";
}
function formatTime(value?: string) {
  if (!value) return "—";
  return new Date(value).toLocaleString("zh-CN", {
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    timeZone: "Asia/Shanghai",
  });
}

function relativeTime(value?: string) {
  if (!value) return "—";
  const diff = Date.now() - new Date(value).getTime();
  const minutes = Math.max(0, Math.floor(diff / 60000));
  if (minutes < 60) return `${minutes} 分钟前`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours} 小时前`;
  return `${Math.floor(hours / 24)} 天前`;
}

function actionLabel(action: FollowUpRecord["actionType"]) {
  return { FOLLOW_UP: "跟进记录", RETURN_VISIT: "完成回访", ESCALATION: "转介升级", CLOSE: "案例结案" }[action] || action;
}

async function loadQueue() {
  queueLoading.value = true;
  loadError.value = "";
  try {
    const [alertResult, caseResult] = await Promise.allSettled([getAlertList({}), getMyCases()]);
    if (alertResult.status === "fulfilled" && alertResult.value.code === 200 && Array.isArray(alertResult.value.data)) {
      alerts.value = alertResult.value.data;
    } else {
      loadError.value = "案例队列加载失败，请稍后重试。";
    }
    if (caseResult.status === "fulfilled" && caseResult.value.code === 200 && Array.isArray(caseResult.value.data)) {
      followUpCases.value = Object.fromEntries(caseResult.value.data.map((item) => [item.alertId, item]));
    }
    if (!selectedId.value && filteredQueue.value.length) {
      selectedId.value = filteredQueue.value[0]?.id ?? null;
    } else if (selectedId.value && !alerts.value.some((item) => item.id === selectedId.value)) {
      selectedId.value = filteredQueue.value[0]?.id || null;
    }
  } finally {
    queueLoading.value = false;
  }
}

async function loadDetail() {
  if (!selectedId.value) {
    detail.value = null;
    followUpRecords.value = [];
    return;
  }
  const alertId = selectedId.value;
  detailLoading.value = true;
  const [detailResult, recordResult] = await Promise.allSettled([
    getAlertSession(alertId),
    getFollowUpRecords(alertId),
  ]);
  if (selectedId.value !== alertId) return;
  if (detailResult.status === "fulfilled" && detailResult.value.code === 200 && detailResult.value.data) {
    detail.value = detailResult.value.data;
  } else {
    detail.value = null;
    ElMessage.error("案例详情加载失败");
  }
  if (recordResult.status === "fulfilled" && recordResult.value.code === 200 && Array.isArray(recordResult.value.data)) {
    followUpRecords.value = recordResult.value.data;
  } else {
    followUpRecords.value = [];
  }
  detailLoading.value = false;
}

async function selectCase(alert: AlertItem) {
  selectedId.value = alert.id;
  followUpText.value = "";
  remindAt.value = "";
  followUpAction.value = "FOLLOW_UP";
}

async function claimSelected() {
  if (!selectedId.value || claiming.value) return;
  claiming.value = true;
  try {
    const res = await claimAlert(selectedId.value);
    if (res.code === 200) {
      ElMessage.success("案例已接警");
      await loadQueue();
      await loadDetail();
    }
  } finally {
    claiming.value = false;
  }
}

function openTransfer() {
  if (detail.value?.status !== "processing") return;
  transferAlertId.value = detail.value.alertId;
  transferUserCode.value = detail.value.userCode;
  transferVisible.value = true;
}

async function handleTransferSuccess() {
  transferVisible.value = false;
  selectedId.value = null;
  detail.value = null;
  followUpRecords.value = [];
  await loadQueue();
}

async function submitFollowUp() {
  if (!detail.value || !canAddFollowUp.value) return;
  if (!followUpText.value.trim()) {
    ElMessage.warning("请填写本次处理记录");
    return;
  }
  submitting.value = true;
  try {
    if (followUpAction.value === "RETURN_VISIT") {
      await completeReturnVisit(detail.value.alertId, { content: followUpText.value.trim() });
    } else if (followUpAction.value === "CLOSE") {
      await closeCase(detail.value.alertId, { content: followUpText.value.trim() });
    } else {
      await addFollowUp(detail.value.alertId, {
        content: followUpText.value.trim(),
        remindAt: remindAt.value || undefined,
      });
    }
    ElMessage.success(followUpActionConfig[followUpAction.value].label + "成功");
    followUpText.value = "";
    remindAt.value = "";
    await loadQueue();
    await loadDetail();
  } finally {
    submitting.value = false;
  }
}

function openQualityFeedback() {
  if (!selectedId.value || !detail.value) return;
  feedbackType.value = detail.value.qualityFeedbackType === "confirmed" ? "confirmed" : "false_positive";
  correctedIntent.value = detail.value.qualityCorrectedIntent || detail.value.intentCode || "";
  correctedRiskLevel.value = (detail.value.qualityCorrectedRiskLevel || "") as typeof correctedRiskLevel.value;
  feedbackReason.value = detail.value.qualityFeedbackReason || "";
  feedbackVisible.value = true;
}

async function submitQualityFeedback() {
  if (!selectedId.value) return;
  if (feedbackType.value === "false_positive" && !feedbackReason.value.trim()) {
    ElMessage.warning("标记误报时请填写反馈说明");
    return;
  }
  feedbackSubmitting.value = true;
  try {
    await submitAlertQualityFeedback(selectedId.value, {
      feedbackType: feedbackType.value,
      correctedIntent: correctedIntent.value || undefined,
      correctedRiskLevel: correctedRiskLevel.value || undefined,
      reason: feedbackReason.value.trim() || undefined,
    });
    ElMessage.success("质量反馈已提交");
    feedbackVisible.value = false;
    await loadDetail();
  } finally {
    feedbackSubmitting.value = false;
  }
}
function openSession() {
  if (selectedId.value) router.push(`/counselor/session/${selectedId.value}`);
}

function openFeedback() {
  if (!selectedId.value) return;
  router.push({ path: "/counselor/feedback", query: { alertId: selectedId.value } });
}

watch(selectedId, () => {
  void loadDetail();
});

watch(counselorAlertRevision, () => {
  void loadQueue();
});

onMounted(() => {
  void loadQueue();
  queueTimer = setInterval(() => {
    if (!queueLoading.value) void loadQueue();
  }, 30000);
});

onUnmounted(() => {
  if (queueTimer) clearInterval(queueTimer);
});
</script>

<template>
  <div class="case-workspace">
    <header class="workspace-head">
      <div>
        <p class="workspace-kicker">CASE WORKSPACE</p>
        <h1>案例工作台</h1>
        <p>从风险预警进入案例上下文，在同一个工作面完成查看、接警、跟进和结案。</p>
      </div>
      <AppButton :loading="queueLoading" @click="loadQueue">
        <template #prefix><el-icon><Refresh /></el-icon></template>
        刷新队列
      </AppButton>
    </header>

    <div class="workspace-grid">
      <aside class="queue-pane">
        <header class="queue-head">
          <div class="queue-title-row">
            <h2>处理队列</h2>
            <span>{{ filteredQueue.length }}</span>
          </div>
          <el-input v-model="keyword" clearable size="small" placeholder="搜索编号、内容或关键词" />
          <div class="queue-tabs">
            <button v-for="tab in [{ key: 'all', label: '全部' }, { key: 'pending', label: '待处理' }, { key: 'processing', label: '处理中' }, { key: 'closed', label: '已结案' }]" :key="tab.key" type="button" :class="{ active: activeStatus === tab.key }" @click="activeStatus = tab.key as QueueStatus">
              {{ tab.label }}<span>{{ queueSummary[tab.key as keyof typeof queueSummary] }}</span>
            </button>
          </div>
          <div class="queue-filters">
            <el-select v-model="riskFilter" clearable size="small" placeholder="全部风险等级">
              <el-option label="高风险" value="high" />
              <el-option label="中风险" value="medium" />
              <el-option label="低风险" value="low" />
            </el-select>
            <el-select v-model="sourceFilter" size="small">
              <el-option label="全部来源" value="all" />
              <el-option label="AI 对话" value="chat" />
              <el-option label="情绪打卡" value="emotion_checkin" />
            </el-select>
          </div>
        </header>

        <div v-loading="queueLoading" class="queue-list">
          <AppEmptyState v-if="!queueLoading && filteredQueue.length === 0" compact variant="no-results" title="没有匹配案例" description="调整搜索词、风险等级或处理状态后再试。" />
          <button
            v-for="item in filteredQueue"
            :key="item.id"
            type="button"
            :class="['queue-row', `queue-row--${item.riskLevel}`, { active: selectedId === item.id }]"
            @click="selectCase(item)"
          >
            <span class="queue-row-top">
              <span class="queue-code">U-{{ item.userCode }}</span>
              <span class="queue-time">{{ relativeTime(item.createTime) }}</span>
            </span>
            <span class="queue-trigger">{{ item.triggerContent || "风险内容待补充" }}</span>
            <span class="queue-meta">
              <span>{{ item.sourceLabel }}</span>
              <span>{{ riskConfig[item.riskLevel]?.label }}</span>
              <span>{{ riskIntentLabel(item.intentCode) }}</span>
              <span>{{ statusConfig[item.status]?.label }}</span>
              <span v-if="followUpCases[item.id]?.lastActionType">{{ followUpCases[item.id]?.lastActionType }}</span>
            </span>
          </button>
        </div>
      </aside>

      <main class="case-canvas">
        <AppEmptyState v-if="!selectedId" title="选择一个案例" description="从左侧队列选择案例后，这里会显示完整上下文和处理记录。" />
        <template v-else>
          <header class="case-head">
            <div class="case-title-row">
              <span class="case-code">{{ selectedAlert?.userCode || detail?.userCode || "—" }}</span>
              <AppStatusBadge v-if="selectedAlert" :tone="riskConfig[selectedAlert.riskLevel]?.tone">{{ riskConfig[selectedAlert.riskLevel]?.label }}</AppStatusBadge>
              <AppStatusBadge v-if="selectedAlert" :tone="riskIntentTone(selectedAlert.intentCode)">{{ riskIntentLabel(selectedAlert.intentCode) }}</AppStatusBadge>
              <AppStatusBadge v-if="selectedAlert" :tone="statusConfig[selectedAlert.status]?.tone">{{ statusConfig[selectedAlert.status]?.label }}</AppStatusBadge>
              <AppStatusBadge v-if="selectedAlert" tone="info">{{ selectedAlert.sourceLabel }}</AppStatusBadge>
            </div>
            <p class="case-subtitle">{{ selectedAlert?.triggerContent || detail?.triggerContent || "案例上下文" }}</p>
            <div class="case-actions">
              <AppButton v-if="selectedAlert?.status === 'pending'" variant="primary" :loading="claiming" @click="claimSelected">接警</AppButton>
              <AppButton v-if="detail?.sessionId" @click="openSession">
                <template #prefix><el-icon><ChatLineRound /></el-icon></template>
                查看完整会话
              </AppButton>
              <AppButton v-if="detail?.status === 'processing'" variant="text" @click="openQualityFeedback">
                质量反馈
              </AppButton>
              <AppButton v-if="detail?.status === 'processing'" variant="text" @click="openTransfer">
                转介给其他疏导师
              </AppButton>
              <AppButton @click="openFeedback">
                <template #prefix><el-icon><Document /></el-icon></template>
                案例反馈
              </AppButton>
            </div>
          </header>

          <div v-loading="detailLoading" class="timeline-scroll">
            <AppEmptyState v-if="!detailLoading && timelineItems.length === 0" compact title="暂无案例记录" description="接警后可以在下方记录跟进内容。" />
            <div v-else class="activity-thread">
              <article v-for="(item, index) in timelineItems" :key="item.key" :class="['activity-entry', `activity-entry--${item.type}`]" :style="{ '--entry-index': index }">
                <time>{{ formatTime(item.time) }}</time>
                <span class="activity-marker" aria-hidden="true" />
                <div class="activity-body">
                  <div class="activity-label">
                    <span>{{ item.label }}</span>
                    <AppStatusBadge v-if="item.type === 'alert'" :tone="item.tone">{{ riskConfig[detail?.riskLevel || 'low']?.label }}</AppStatusBadge>
                  </div>
                  <p>{{ item.content }}</p>
                </div>
              </article>
            </div>
          </div>

          <footer class="composer">
            <div v-if="canAddFollowUp" class="composer-inner">
              <div class="composer-tabs">
                <button v-for="(config, key) in followUpActionConfig" :key="key" type="button" :class="{ active: followUpAction === key }" @click="followUpAction = key as FollowUpAction">
                  {{ config.label }}
                </button>
              </div>
              <p class="composer-hint">{{ followUpActionConfig[followUpAction].description }}</p>
              <el-input v-model="followUpText" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="记录本次处理内容" />
              <div class="composer-footer">
                <el-date-picker v-if="followUpAction === 'FOLLOW_UP'" v-model="remindAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="安排下次回访（可选）" size="small" />
                <AppButton variant="primary" :loading="submitting" @click="submitFollowUp">{{ followUpActionConfig[followUpAction].label }}</AppButton>
              </div>
            </div>
            <p v-else class="composer-locked">{{ composerHint }}</p>
          </footer>
        </template>
      </main>

      <aside class="context-rail">
        <template v-if="selectedAlert">
          <div class="context-title">
            <span>案例上下文</span>
            <el-icon><User /></el-icon>
          </div>
          <dl class="context-list">
            <div><dt>来访者编号</dt><dd>{{ selectedAlert.userCode }}</dd></div>
            <div><dt>风险等级</dt><dd>{{ riskConfig[selectedAlert.riskLevel]?.label }}</dd></div>
            <div><dt>风险意图</dt><dd>{{ riskIntentLabel(selectedAlert.intentCode) }}</dd></div>
            <div><dt>判定来源</dt><dd>{{ selectedAlert.intentSource || selectedAlert.classificationSource || "规则" }}</dd></div>
            <div v-if="selectedAlert.intentConfidence != null"><dt>意图置信度</dt><dd>{{ Math.round(selectedAlert.intentConfidence * 100) }}%</dd></div>
            <div><dt>当前状态</dt><dd>{{ statusConfig[selectedAlert.status]?.label }}</dd></div>
            <div><dt>负责疏导师</dt><dd>{{ selectedAlert.counselorName || "未分配" }}</dd></div>
            <div><dt>触发时间</dt><dd>{{ formatTime(selectedAlert.createTime) }}</dd></div>
            <div><dt>等待时长</dt><dd>{{ relativeTime(selectedAlert.createTime) }}</dd></div>
          </dl>
          <section v-if="detail?.emotionContext" class="context-section">
            <h3>情绪打卡</h3>
            <p>情绪：{{ emotionLabel(detail.emotionContext.emotionType) }}；强度：{{ detail.emotionContext.intensity }}/5</p>
            <span v-if="detail.emotionContext.tags">标签：{{ detail.emotionContext.tags }}</span>
            <span v-if="detail.emotionContext.diaryText">记录摘要：{{ detail.emotionContext.diaryText }}</span>
          </section>
          <section v-if="detail?.emotionContext?.riskReasons?.length" class="context-section">
            <h3>规则触发原因</h3>
            <p v-for="reason in detail.emotionContext.riskReasons" :key="reason" class="reason-line">{{ reason }}</p>
          </section>
          <section v-if="detail?.emotionContext?.trend?.length" class="context-section">
            <h3>最近 7 天情绪趋势</h3>
            <div v-for="point in detail.emotionContext.trend" :key="point.date" class="trend-line">
              <span>{{ point.date }}</span>
              <strong>{{ emotionLabel(point.emotionType) }}</strong>
              <em>{{ point.intensity }}/5</em>
            </div>
          </section>          <section class="context-section">
            <h3>风险关键词</h3>
            <p>{{ selectedAlert.riskKeywords || "未提取到关键词" }}</p>
          </section>
          <section class="context-section">
            <h3>判断依据</h3>
            <p>{{ selectedAlert.judgeBasis || detail?.judgeBasis || "暂无判断依据" }}</p>
          </section>
          <section v-if="detail?.qualityFeedbackType" class="context-section">
            <h3>预警质量反馈</h3>
            <p>{{ detail.qualityFeedbackType === "false_positive" ? "已标记为误报" : "已确认预警有效" }}</p>
            <span v-if="detail.qualityCorrectedIntent">修正意图：{{ riskIntentLabel(detail.qualityCorrectedIntent) }}</span>
            <span v-if="detail.qualityCorrectedRiskLevel">修正等级：{{ riskConfig[detail.qualityCorrectedRiskLevel]?.label || detail.qualityCorrectedRiskLevel }}</span>
            <span v-if="detail.qualityFeedbackReason">原因：{{ detail.qualityFeedbackReason }}</span>
          </section>          <section v-if="selectedFollowUp" class="context-section">
            <h3>最近跟进</h3>
            <p>{{ selectedFollowUp.lastFollowUpContent || "暂无跟进记录" }}</p>
            <span>{{ formatTime(selectedFollowUp.lastFollowUpTime) }}</span>
          </section>
        </template>
        <AppEmptyState v-else compact title="尚未选择案例" description="选择案例后查看风险关键词和处理上下文。" />
      </aside>
    </div>
    <CounselorTransferDialog
      v-model="transferVisible"
      :alert-id="transferAlertId"
      :user-code="transferUserCode"
      @success="handleTransferSuccess"
    />

    <el-dialog v-model="feedbackVisible" title="预警质量反馈" width="520px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="反馈结论">
          <el-radio-group v-model="feedbackType">
            <el-radio-button value="confirmed">确认有效</el-radio-button>
            <el-radio-button value="false_positive">标记误报</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="正确的风险意图">
          <el-select v-model="correctedIntent" clearable placeholder="请选择，可留空" style="width: 100%">
            <el-option v-for="option in RISK_INTENT_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="正确的风险等级">
          <el-select v-model="correctedRiskLevel" clearable placeholder="请选择，可留空" style="width: 100%">
            <el-option label="高风险" value="high" />
            <el-option label="中风险" value="medium" />
            <el-option label="低风险" value="low" />
            <el-option label="无风险" value="none" />
          </el-select>
        </el-form-item>
        <el-form-item label="反馈说明">
          <el-input
            v-model="feedbackReason"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="说明判断依据，例如：情绪波动与近期考试有关，未发现明显风险"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="feedbackVisible = false">取消</el-button>
        <el-button type="primary" :loading="feedbackSubmitting" @click="submitQualityFeedback">提交反馈</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.case-workspace {
  display: flex;
  flex-direction: column;
  height: calc(100vh - var(--mb-header-height) - 48px);
  min-height: 640px;
}

.workspace-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--mb-border-strong);
}

.workspace-kicker {
  margin: 0 0 5px;
  color: var(--mb-text-muted);
  font-family: "Consolas", monospace;
  font-size: 13px;
  letter-spacing: 0.8px;
}

.workspace-head h1 {
  margin: 0;
  color: var(--mb-text);
  font-size: 24px;
  font-weight: 620;
  letter-spacing: -0.5px;
}

.workspace-head p:last-child {
  margin: 5px 0 0;
  color: var(--mb-text-muted);
  font-size: 13px;
}

.workspace-grid {
  display: grid;
  grid-template-columns: 290px minmax(0, 1fr) 260px;
  min-height: 0;
  flex: 1;
}

.queue-pane,
.context-rail {
  min-height: 0;
  background: var(--mb-card);
}

.queue-pane {
  display: flex;
  flex-direction: column;
  border-right: 1px solid var(--mb-border);
}

.queue-head {
  display: grid;
  gap: 9px;
  padding: 14px 12px 12px;
  border-bottom: 1px solid var(--mb-border);
}

.queue-title-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.queue-title-row h2 {
  margin: 0;
  color: var(--mb-text);
  font-size: 14px;
  font-weight: 620;
}

.queue-title-row span {
  color: var(--mb-text-muted);
  font-family: "Consolas", monospace;
  font-size: 13px;
}

.queue-tabs {
  display: flex;
  gap: 4px;
  overflow-x: auto;
}

.queue-tabs button,
.composer-tabs button {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 0;
  border: 0;
  border-bottom: 1px solid transparent;
  color: var(--mb-text-muted);
  background: transparent;
  font-size: 13px;
  white-space: nowrap;
  cursor: pointer;
}

.queue-tabs button span {
  font-family: "Consolas", monospace;
  font-size: 13px;
}

.queue-tabs button.active,
.composer-tabs button.active {
  color: var(--mb-primary-dark);
  border-bottom-color: var(--mb-primary);
}

.queue-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}

.queue-row {
  display: grid;
  gap: 5px;
  width: 100%;
  padding: 12px 12px 11px 10px;
  border: 0;
  border-left: 2px solid transparent;
  border-bottom: 1px solid var(--mb-border);
  color: var(--mb-text);
  background: transparent;
  text-align: left;
  cursor: pointer;
}

.queue-row:hover,
.queue-row.active {
  background: var(--mb-surface-muted);
}

.queue-row.active {
  border-left-color: var(--mb-primary);
}

.queue-row--high { border-left-color: var(--mb-danger); }
.queue-row--medium { border-left-color: var(--mb-warning); }
.queue-row--low { border-left-color: var(--mb-text-muted); }

.queue-row-top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}

.queue-code {
  color: var(--mb-text);
  font-family: "Consolas", monospace;
  font-size: 13px;
  font-weight: 600;
}

.queue-time {
  color: var(--mb-text-muted);
  font-size: 13px;
}

.queue-trigger {
  overflow: hidden;
  color: var(--mb-text-secondary);
  font-size: 13px;
  line-height: 1.5;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.queue-meta {
  display: flex;
  gap: 10px;
  color: var(--mb-text-muted);
  font-size: 13px;
}

.case-canvas {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  background: var(--mb-bg);
}

.case-head {
  padding: 16px 20px 14px;
  border-bottom: 1px solid var(--mb-border);
  background: var(--mb-card);
}

.case-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.case-code {
  color: var(--mb-text);
  font-family: "Consolas", monospace;
  font-size: 16px;
  font-weight: 600;
}

.case-subtitle {
  max-width: 760px;
  margin: 8px 0 0;
  color: var(--mb-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.case-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 13px;
}

.timeline-scroll {
  flex: 1;
  min-height: 0;
  padding: 18px 24px;
  overflow-y: auto;
}

.activity-thread {
  max-width: 760px;
  margin: 0 auto;
}

.activity-entry {
  display: grid;
  grid-template-columns: 72px 14px minmax(0, 1fr);
  gap: 10px;
  padding-bottom: 18px;
}

.activity-entry time {
  padding-top: 2px;
  color: var(--mb-text-muted);
  font-family: "Consolas", monospace;
  font-size: 13px;
  text-align: right;
}

.activity-marker {
  position: relative;
  width: 7px;
  height: 7px;
  margin-top: 4px;
  border-radius: 50%;
  background: var(--mb-border-strong);
}

.activity-entry:not(:last-child) .activity-marker::after {
  content: "";
  position: absolute;
  top: 11px;
  left: 3px;
  width: 1px;
  height: calc(100% + 22px);
  background: var(--mb-border);
}

.activity-entry--alert .activity-marker { background: var(--mb-danger); }
.activity-entry--followup .activity-marker,
.activity-entry--close .activity-marker { background: var(--mb-primary); }
.activity-entry--user .activity-marker { background: var(--mb-text-secondary); }

.activity-body {
  min-width: 0;
  padding: 0 0 0 4px;
}

.activity-label {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--mb-text-muted);
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.35px;
}

.activity-body > p {
  margin: 7px 0 0;
  padding: 10px 12px;
  border: 1px solid var(--mb-border);
  border-radius: 4px;
  color: var(--mb-text-secondary);
  background: var(--mb-card);
  font-size: 13px;
  line-height: 1.7;
  white-space: pre-wrap;
}

.activity-entry--alert .activity-body > p {
  border-left: 2px solid var(--mb-danger);
}

.activity-entry--followup .activity-body > p,
.activity-entry--close .activity-body > p {
  border-left: 2px solid var(--mb-primary);
}

.activity-entry--user .activity-body > p {
  background: var(--mb-surface-muted);
}

.composer {
  flex: 0 0 auto;
  padding: 12px 20px 14px;
  border-top: 1px solid var(--mb-border);
  background: var(--mb-card);
}

.composer-inner {
  max-width: 760px;
  margin: 0 auto;
}

.composer-tabs {
  display: flex;
  gap: 14px;
}

.composer-hint {
  margin: 5px 0 8px;
  color: var(--mb-text-muted);
  font-size: 13px;
}

.composer-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 8px;
}

.composer-locked {
  margin: 0;
  color: var(--mb-text-muted);
  font-size: 13px;
  text-align: center;
}

.context-rail {
  border-left: 1px solid var(--mb-border);
  padding: 14px 16px;
  overflow-y: auto;
}

.context-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--mb-border-strong);
  color: var(--mb-text);
  font-size: 13px;
  font-weight: 600;
}

.context-list {
  margin: 0;
}

.context-list > div {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 7px 0;
  border-bottom: 1px solid var(--mb-border);
}

.context-list dt {
  color: var(--mb-text-muted);
  font-size: 13px;
}

.context-list dd {
  margin: 0;
  color: var(--mb-text-secondary);
  font-size: 13px;
  text-align: right;
}

.context-section {
  padding: 12px 0;
  border-bottom: 1px solid var(--mb-border);
}

.context-section h3 {
  margin: 0 0 6px;
  color: var(--mb-text-muted);
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.4px;
}

.context-section p {
  margin: 0;
  color: var(--mb-text-secondary);
  font-size: 13px;
  line-height: 1.65;
  white-space: pre-wrap;
}

.context-section > span {
  display: block;
  margin-top: 5px;
  color: var(--mb-text-muted);
  font-size: 13px;
}

/* Workbench interactions */
.queue-row { transition: background-color 0.16s ease, border-color 0.16s ease, transform 0.16s ease; }
@media (hover: hover) { .queue-row:hover { transform: translateX(2px); } }
.activity-entry { animation: mb-thread-enter 0.3s ease both; animation-delay: calc(var(--entry-index, 0) * 45ms); }
.activity-marker { transition: transform 0.16s ease, box-shadow 0.16s ease; }
.activity-entry:hover .activity-marker { transform: scale(1.35); box-shadow: 0 0 0 3px rgba(36, 91, 82, 0.1); }
.composer-inner { transition: transform 0.18s ease; }
.composer-inner:focus-within { transform: translateY(-2px); }
.context-list > div { transition: background-color 0.16s ease; }
.context-list > div:hover { background: var(--mb-surface-muted); }
@keyframes mb-thread-enter { from { opacity: 0; transform: translateY(6px); } to { opacity: 1; transform: translateY(0); } }
@media (max-width: 1180px) {
  .case-workspace {
    height: auto;
    min-height: 0;
  }

  .workspace-grid {
    grid-template-columns: 270px minmax(0, 1fr);
    grid-template-rows: minmax(560px, 1fr) auto;
  }

  .queue-pane {
    min-height: 560px;
  }

  .context-rail {
    grid-column: 1 / -1;
    display: grid;
    grid-template-columns: 1fr 1fr 1fr;
    gap: 0 20px;
    border-top: 1px solid var(--mb-border);
    border-left: 0;
  }

  .context-title {
    grid-column: 1 / -1;
  }
}

@media (max-width: 768px) {
  .workspace-head {
    flex-direction: column;
  }

  .workspace-grid {
    display: flex;
    flex-direction: column;
  }

  .queue-pane {
    max-height: 260px;
    border-right: 0;
    border-bottom: 1px solid var(--mb-border);
  }

  .queue-head {
    padding: 10px 0;
  }

  .queue-list {
    max-height: 150px;
  }

  .case-canvas {
    min-height: 620px;
  }

  .case-head,
  .composer {
    padding-right: 0;
    padding-left: 0;
  }

  .timeline-scroll {
    padding: 16px 0;
  }

  .activity-entry {
    grid-template-columns: 54px 12px minmax(0, 1fr);
    gap: 6px;
  }

  .context-rail {
    display: block;
    padding: 14px 0;
  }

  .composer-footer {
    align-items: stretch;
    flex-direction: column;
  }
}

/* Emotion check-in alert context */
.queue-filters {
  display: flex;
  align-items: center;
  gap: 8px;
}

.queue-filters :deep(.el-select) {
  width: 118px;
}

.activity-entry--emotion .activity-marker {
  background: var(--mb-primary);
}

.activity-entry--emotion .activity-body > p {
  border-left: 2px solid var(--mb-primary);
  background: #f4f8f5;
}

.reason-line + .reason-line {
  margin-top: 4px;
}

.trend-line {
  display: grid;
  grid-template-columns: 88px 1fr auto;
  gap: 8px;
  align-items: center;
  padding: 5px 0;
  border-bottom: 1px solid var(--mb-border);
  color: var(--mb-text-secondary);
  font-size: 12px;
}

.trend-line:last-child {
  border-bottom: 0;
}

.trend-line strong {
  color: var(--mb-text);
  font-weight: 550;
}

.trend-line em {
  color: var(--mb-text-muted);
  font-style: normal;
}

@media (max-width: 768px) {
  .queue-filters {
    width: 100%;
  }

  .queue-filters :deep(.el-select) {
    flex: 1;
    width: auto;
  }
}</style>
