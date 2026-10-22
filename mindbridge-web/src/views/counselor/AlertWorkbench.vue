<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from "vue";
import { useRouter } from "vue-router";
import {
  WarningFilled,
  CircleCloseFilled,
  Clock,
  Calendar,
  CircleCheckFilled,
  View,
  Pointer,
  Search,
  Refresh,
} from "@element-plus/icons-vue";
import { ElMessage, ElMessageBox, ElNotification } from "element-plus";
import { getAlertList, getAlertStats, claimAlert } from "@/api/counselor";
import type { AlertItem, AlertStats } from "@/api/counselor";
import { issueTypeLabel } from "@/utils/issueType";
import { riskIntentLabel, riskIntentTone } from "@/utils/riskIntent";

const router = useRouter();

// ===== 数据 =====
const loading = ref(false);
const alertList = ref<AlertItem[]>([]);
const stats = ref<AlertStats>({
  pending: 0,
  highRisk: 0,
  todayNew: 0,
  closed: 0,
  processing: 0,
});

// ===== 筛选条件 =====
const statusFilter = ref(""); // '' 全部 / pending / processing / closed / ignored
const riskFilter = ref(""); // '' 全部 / high / medium / low
const keyword = ref("");

// ===== 轮询：新预警提醒 =====
const knownIds = ref<Set<number>>(new Set());
const POLL_INTERVAL = 30000; // 30 秒
let pollTimer: ReturnType<typeof setInterval> | null = null;
let isFirstLoad = true;

/** 风险等级配置 */
type StatusTone = "neutral" | "info" | "primary" | "success" | "warning" | "danger";
const riskConfig: Record<string, { label: string; tag: StatusTone; color: string }> = {
  high: { label: "高风险", tag: "danger", color: "#b5443e" },
  medium: { label: "中风险", tag: "warning", color: "#a9773e" },
  low: { label: "低风险", tag: "info", color: "#6b7973" },
};

/** 状态配置 */
const statusConfig: Record<string, { label: string; tag: StatusTone }> = {
  pending: { label: "待处理", tag: "warning" },
  processing: { label: "处理中", tag: "primary" },
  closed: { label: "已结案", tag: "success" },
  ignored: { label: "已忽略", tag: "info" },
};

/** 统计卡片配置 */
const statCards = computed(() => [
  { key: "pending", label: "待处理预警", value: stats.value.pending, icon: WarningFilled, color: "#a9773e", bg: "rgba(230, 162, 60, 0.12)" },
  { key: "highRisk", label: "高风险未处理", value: stats.value.highRisk, icon: CircleCloseFilled, color: "#b5443e", bg: "rgba(181, 68, 62, 0.12)" },
  { key: "todayNew", label: "今日新增", value: stats.value.todayNew, icon: Calendar, color: "#2f6b62", bg: "rgba(47, 107, 98, 0.12)" },
  { key: "processing", label: "处理中", value: stats.value.processing, icon: Clock, color: "#c67a52", bg: "rgba(198, 122, 82, 0.12)" },
  { key: "closed", label: "已结案", value: stats.value.closed, icon: CircleCheckFilled, color: "#4f7f65", bg: "rgba(79, 127, 101, 0.12)" },
]);

// ===== 数据加载 =====
async function fetchList(notifyNew = false) {
  try {
    const res = await getAlertList({
      status: statusFilter.value || undefined,
      riskLevel: riskFilter.value || undefined,
      keyword: keyword.value.trim() || undefined,
    });
    if (res.code === 200 && Array.isArray(res.data)) {
      const list = res.data;

      // 新预警检测（仅在轮询且非首次加载时提醒）
      if (notifyNew && !isFirstLoad) {
        const newAlerts = list.filter((item) => !knownIds.value.has(item.id));
        if (newAlerts.length > 0) {
          const highCount = newAlerts.filter((item) => item.riskLevel === "high").length;
          ElNotification({
            title: "收到新预警提醒",
            message: highCount > 0
              ? `检测到 ${newAlerts.length} 条新预警，其中 ${highCount} 条为高风险，请及时处理！`
              : `检测到 ${newAlerts.length} 条新预警，请及时处理。`,
            type: highCount > 0 ? "error" : "warning",
            duration: 8000,
            onClick: () => {
              statusFilter.value = "";
              riskFilter.value = "";
              fetchList(false);
            },
          });
        }
      }

      alertList.value = list;
      knownIds.value = new Set(list.map((item) => item.id));
      isFirstLoad = false;
    }
  } catch {
    // 拦截器已统一提示
  }
}

async function fetchStats() {
  try {
    const res = await getAlertStats();
    if (res.code === 200 && res.data) {
      stats.value = res.data;
    }
  } catch {
    // 拦截器已统一提示
  }
}

async function refreshAll(notifyNew = false) {
  await Promise.all([fetchList(notifyNew), fetchStats()]);
}

function focusHighRisk() {
  statusFilter.value = "pending";
  riskFilter.value = "high";
  fetchList(false);
}

// ===== 交互 =====
/** 接警 */
async function handleClaim(row: AlertItem) {
  try {
    await ElMessageBox.confirm(
      `确认接警「${riskConfig[row.riskLevel]?.label ?? row.riskLevel} · ${row.userCode}」这条预警吗？接警后该预警将归入你的处理任务。`,
      "接警确认",
      { confirmButtonText: "确认接警", cancelButtonText: "取消", type: "warning" }
    );
    const res = await claimAlert(row.id);
    if (res.code === 200) {
      ElMessage.success("接警成功，已加入处理中");
      refreshAll(false);
    }
  } catch {
    // 取消或失败
  }
}

/** 查看脱敏会话 */
function viewSession(row: AlertItem) {
  const role = localStorage.getItem("role");
  if (row.status === "pending" && !row.counselorName && role !== "admin") {
    ElMessage.warning("该预警尚未接警，请先接警后再查看脱敏会话");
    return;
  }
  router.push(`/counselor/session/${row.id}`);
}

/** 重置筛选 */
function resetFilters() {
  statusFilter.value = "";
  riskFilter.value = "";
  keyword.value = "";
  refreshAll(false);
}

// ===== 生命周期 =====
onMounted(async () => {
  await refreshAll(false);
  pollTimer = setInterval(() => refreshAll(true), POLL_INTERVAL);
});

onUnmounted(() => {
  if (pollTimer) {
    clearInterval(pollTimer);
    pollTimer = null;
  }
});
</script>

<template>
  <div class="workbench">
    <!-- 头部 -->
    <div class="page-header">
      <div>
        <h2 class="page-title">预警工作台</h2>
        <p class="page-subtitle">AI 风险检测触发的预警，按风险等级优先处理 · 每 30 秒自动刷新</p>
      </div>
      <el-button :icon="Refresh" @click="refreshAll(false)">刷新</el-button>
    </div>

    <!-- 统计卡片 -->
    <div class="stat-grid">
      <div
        v-for="card in statCards"
        :key="card.key"
        class="stat-card"
        :style="{ '--card-color': card.color, '--card-bg': card.bg }"
      >
        <div class="stat-icon">
          <el-icon :size="24"><component :is="card.icon" /></el-icon>
        </div>
        <div class="stat-info">
          <div class="stat-value">{{ card.value }}</div>
          <div class="stat-label">{{ card.label }}</div>
        </div>
      </div>
    </div>

    <div v-if="stats.highRisk > 0" class="triage-banner">
      <div class="triage-icon"><el-icon :size="22"><WarningFilled /></el-icon></div>
      <div class="triage-copy">
        <strong>当前有 {{ stats.highRisk }} 条高风险预警需要优先关注</strong>
        <span>建议先处理未接警的高风险案例，再处理中低风险任务。</span>
      </div>
      <el-button type="danger" round plain @click="focusHighRisk">查看高风险</el-button>
    </div>

    <!-- 筛选区 -->
    <div class="filter-bar">
      <el-radio-group v-model="statusFilter" @change="fetchList(false)">
        <el-radio-button value="">全部</el-radio-button>
        <el-radio-button value="pending">待处理</el-radio-button>
        <el-radio-button value="processing">处理中</el-radio-button>
        <el-radio-button value="closed">已结案</el-radio-button>
        <el-radio-button value="ignored">已忽略</el-radio-button>
      </el-radio-group>

      <div class="filter-right">
        <el-select v-model="riskFilter" placeholder="风险等级" clearable style="width: 130px" @change="fetchList(false)">
          <el-option label="高风险" value="high" />
          <el-option label="中风险" value="medium" />
          <el-option label="低风险" value="low" />
        </el-select>
        <el-input
          v-model="keyword"
          placeholder="搜索来访者编号 / 内容摘要"
          clearable
          style="width: 240px"
          :prefix-icon="Search"
          @keyup.enter="fetchList(false)"
          @clear="fetchList(false)"
        />
        <el-button type="primary" @click="fetchList(false)">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </div>
    </div>

    <!-- 预警列表 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="alertList" stripe style="width: 100%">
        <el-table-column prop="id" label="预警ID" width="80" />
        <el-table-column label="来访者编号" width="110">
          <template #default="{ row }">
            <span class="user-code">{{ row.userCode }}</span>
          </template>
        </el-table-column>
        <el-table-column label="风险等级" width="100">
          <template #default="{ row }">
            <AppStatusBadge :tone="riskConfig[row.riskLevel]?.tag">
              {{ riskConfig[row.riskLevel]?.label ?? row.riskLevel }}
            </AppStatusBadge>
          </template>
        </el-table-column>
        <el-table-column label="风险意图" width="120">
          <template #default="{ row }">
            <AppStatusBadge :tone="riskIntentTone(row.intentCode)">
              {{ riskIntentLabel(row.intentCode) }}
            </AppStatusBadge>
          </template>
        </el-table-column>
        <el-table-column label="问题领域" width="110">
          <template #default="{ row }">
            <span>{{ issueTypeLabel(row.issueType) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="triggerContent" label="触发内容摘要" min-width="240" show-overflow-tooltip />
        <el-table-column label="风险关键词" width="150">
          <template #default="{ row }">
            <span v-if="row.riskKeywords" class="keyword">{{ row.riskKeywords }}</span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <AppStatusBadge :tone="statusConfig[row.status]?.tag">
              {{ statusConfig[row.status]?.label ?? row.status }}
            </AppStatusBadge>
          </template>
        </el-table-column>
        <el-table-column label="归属" width="100">
          <template #default="{ row }">
            <AppStatusBadge :tone="row.publicPool ? 'info' : 'primary'">
              {{ row.publicPool ? "公共池" : "定向给我" }}
            </AppStatusBadge>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="160">
          <template #default="{ row }">
            {{ row.createTime ? row.createTime.replace("T", " ") : "—" }}
          </template>
        </el-table-column>
        <el-table-column label="接警人" width="100">
          <template #default="{ row }">
            <span>{{ row.counselorName || "—" }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :icon="View" @click="viewSession(row)">查看会话</el-button>
            <el-button
              v-if="row.status === 'pending'"
              link
              type="warning"
              :icon="Pointer"
              @click="handleClaim(row)"
            >
              接警
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无预警数据" />
        </template>
      </el-table>
    </div>
  </div>
</template>

<style scoped>
.workbench {
  max-width: 1400px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  margin-bottom: 20px;
}

.page-title {
  font-size: 22px;
  font-weight: 700;
  color: #1f2d2a;
  margin: 0 0 6px;
}

.page-subtitle {
  font-size: 14px;
  color: #6b7973;
  margin: 0;
}

/* ===== 统计卡片 ===== */
.stat-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 16px;
  margin-bottom: 20px;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 20px;
  background: #fff;
  border-radius: 16px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
  border: 1px solid rgba(47, 107, 98, 0.08);
  transition: transform 0.25s ease, box-shadow 0.25s ease;
}

.stat-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 6px 20px rgba(0, 0, 0, 0.07);
}

.stat-icon {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--card-color);
  background: var(--card-bg);
  flex-shrink: 0;
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: #1f2d2a;
  line-height: 1.2;
}

.stat-label {
  font-size: 14px;
  color: #6b7973;
  margin-top: 2px;
}

/* ===== 筛选区 ===== */
.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  background: #fff;
  padding: 14px 18px;
  border-radius: 12px;
  margin-bottom: 16px;
  border: 1px solid rgba(47, 107, 98, 0.08);
}

.filter-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

/* ===== 列表 ===== */
.table-card {
  background: #fff;
  border-radius: 16px;
  padding: 8px 16px 16px;
  border: 1px solid rgba(47, 107, 98, 0.08);
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}

.user-code {
  font-weight: 600;
  color: #2f6b62;
  font-family: "Consolas", monospace;
}

.keyword {
  color: #b5443e;
  font-size: 13px;
}

.muted {
  color: #8a9691;
}

/* ===== 响应式 ===== */
@media (max-width: 1024px) {
  .stat-grid {
    grid-template-columns: repeat(3, 1fr);
  }
}

@media (max-width: 768px) {
  .stat-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .filter-bar {
    flex-direction: column;
    align-items: stretch;
  }

  .filter-right {
    justify-content: flex-start;
  }
}

.triage-banner {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 16px;
  padding: 15px 17px;
  border: 1px solid rgba(217, 92, 92, 0.22);
  border-radius: var(--mb-radius-lg);
  background: #fbf2ed;
  box-shadow: var(--mb-shadow-sm);
}

.triage-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  flex: 0 0 auto;
  border-radius: 12px;
  color: var(--mb-danger);
  background: rgba(217, 92, 92, 0.12);
}

.triage-copy { flex: 1; min-width: 0; }
.triage-copy strong { display: block; color: var(--mb-text); font-size: 14px; }
.triage-copy span { display: block; margin-top: 4px; color: var(--mb-text-muted); font-size: 13px; }

@media (max-width: 768px) {
  .triage-banner { align-items: flex-start; flex-wrap: wrap; }
  .triage-banner .el-button { width: 100%; }
}</style>
