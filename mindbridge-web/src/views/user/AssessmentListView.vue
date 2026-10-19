<script setup lang="ts">
import { ref, onMounted } from "vue";
import { useRouter } from "vue-router";
import { SCALES, getLatestAssessment } from "@/api/assessment";
import { WarningFilled } from "@element-plus/icons-vue";

const router = useRouter();

interface LatestAssessment {
  scaleType: string;
  createTime: string;
  totalScore?: number;
  riskLevel?: string;
}
interface ScaleItem {
  scaleType: string;
  name: string;
  desc: string;
  target: string;
  questionCount: number;
}

const scales = ref<ScaleItem[]>(SCALES);
const latestRecord = ref<LatestAssessment | null>(null);
const loading = ref(false);

const REVIEW_DAYS = 14;

function goToAssessment(scaleType: string) {
  router.push("/user/assessment/" + scaleType);
}

function goToHistory(scaleType: string) {
  router.push("/user/assessment/history/" + scaleType);
}


async function fetchLatest() {
  loading.value = true;
  try {
    const res = await getLatestAssessment();
    latestRecord.value = res.data.data;
  } catch {
    latestRecord.value = null;
  } finally {
    loading.value = false;
  }
}

function isOverdue(dateStr: string): boolean {
  const last = new Date(dateStr).getTime();
  const now = Date.now();
  return (now - last) / (1000 * 60 * 60 * 24) > REVIEW_DAYS;
}

onMounted(() => {
  fetchLatest();
});
</script>

<template>
  <div class="assessment-list-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">心理测评</h1>
        <p class="page-subtitle">选择一份量表，了解你近期的心理状态</p>
      </div>
    </div>

    <!-- 复测提醒 -->
    <div v-if="latestRecord && !loading" class="review-banner"
         :class="{ overdue: isOverdue(latestRecord.createTime) }">
      <el-icon :size="20"><WarningFilled /></el-icon>
      <span>
        {{ isOverdue(latestRecord.createTime)
          ? "距离上次测评已超过14天，建议复测以了解最新状态"
          : "您已完成测评，距离上次测评距今 " + Math.floor((Date.now() - new Date(latestRecord.createTime).getTime()) / (1000 * 60 * 60 * 24)) + " 天" }}
      </span>
      <el-button
        v-if="isOverdue(latestRecord.createTime)"
        size="small"
        round
        type="primary"
        @click="goToAssessment(latestRecord.scaleType)"
      >
        立即复测
      </el-button>
    </div>

    <!-- 量表卡片 -->
    <div class="scale-list">
      <div v-for="scale in scales" :key="scale.scaleType" class="scale-card">
        <div class="scale-header">
          <span class="scale-type-tag">{{ scale.scaleType }}</span>
          <span class="scale-count">{{ scale.questionCount }} 题</span>
        </div>
        <h2 class="scale-name">{{ scale.name }}</h2>
        <p class="scale-desc">{{ scale.desc }}</p>
        <p class="scale-target">适用：{{ scale.target }}</p>
        <div class="scale-actions">
          <el-button class="start-btn" @click="goToAssessment(scale.scaleType)">
            开始测评
          </el-button>
          <el-button class="history-btn" @click="goToHistory(scale.scaleType)">
            查看历史
          </el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.assessment-list-page {
  max-width: 900px;
  margin: 0 auto;
}

.page-header {
  margin-bottom: 24px;
}

.page-title {
  font-size: 26px;
  font-weight: 700;
  color: var(--mb-text);
  margin: 0 0 4px;
}

.page-subtitle {
  font-size: 14px;
  color: var(--mb-text-muted);
  margin: 0;
}

/* ===== 复测提醒 Banner ===== */
.review-banner {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 18px;
  border-radius: 12px;
  background: rgba(47, 107, 98, 0.08);
  color: var(--mb-primary);
  font-size: 14px;
  margin-bottom: 24px;
  flex-wrap: wrap;
}

.review-banner.overdue {
  background: rgba(230, 162, 60, 0.10);
  color: #a9773e;
}

.review-banner .el-button {
  margin-left: auto;
}

/* ===== 量表卡片 ===== */
.scale-list {
  display: grid;
  grid-template-columns: 1fr;
  gap: 20px;
}

.scale-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: 16px;
  padding: 28px 28px 24px;
  box-shadow: 0 2px 12px rgba(47, 107, 98, 0.06);
  transition: all 0.3s ease;
}

.scale-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 24px rgba(47, 107, 98, 0.12);
}

.scale-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.scale-type-tag {
  display: inline-block;
  padding: 4px 12px;
  border-radius: 20px;
  font-size: 13px;
  font-weight: 700;
  color: #fff;
  background: var(--mb-primary);
  letter-spacing: 0.5px;
}

.scale-count {
  font-size: 14px;
  color: #6b7973;
}

.scale-name {
  font-size: 20px;
  font-weight: 700;
  color: var(--mb-text);
  margin: 0 0 8px;
}

.scale-desc {
  font-size: 14px;
  color: var(--mb-text-secondary);
  line-height: 1.7;
  margin: 0 0 8px;
}

.scale-target {
  font-size: 14px;
  color: var(--mb-text-muted);
  margin: 0 0 20px;
}

.scale-actions {
  display: flex;
  gap: 12px;
}

.start-btn {
  flex: 1;
  height: 44px;
  border-radius: 22px;
  font-size: 15px;
  font-weight: 600;
  color: #fff;
  background: var(--mb-primary);
  border: none;
}

.start-btn:hover {
  opacity: 0.92;
  color: #fff;
}

.history-btn {
  height: 44px;
  border-radius: 22px;
  font-size: 14px;
  color: var(--mb-primary);
  border: 1.5px solid var(--mb-primary);
}

.history-btn:hover {
  color: #fff;
  background: var(--mb-primary);
}

@media (max-width: 480px) {
  .scale-card {
    padding: 20px 16px 18px;
  }
  .scale-actions {
    flex-direction: column;
  }
}

/* Final visual pass */
.assessment-list-page { max-width: 980px; }
.page-header { padding-bottom: 18px; border-bottom: 1px solid var(--mb-border); }
.page-title { font-size: 24px; font-weight: 650; letter-spacing: -0.3px; }
.review-banner { padding: 12px 14px; border: 1px solid var(--mb-border); border-radius: 8px; color: var(--mb-text-secondary); background: var(--mb-surface-muted); font-size: 14px; }
.review-banner.overdue { border-color: #ead6cc; color: #7d4b42; background: #fbf2ed; }
.scale-list { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; }
.scale-card { padding: 24px; border: 1px solid var(--mb-border); border-radius: var(--mb-radius-lg); background: var(--mb-card); box-shadow: none; transition: border-color var(--mb-motion); }
.scale-card:hover { transform: none; box-shadow: none; border-color: var(--mb-border-strong); }
.scale-type-tag { padding: 4px 8px; border-radius: 4px; color: var(--mb-primary-dark); background: var(--mb-primary-soft); font-size: 13px; font-weight: 650; }
.scale-count { color: var(--mb-text-muted); }
.scale-name { font-size: 18px; font-weight: 600; }
.scale-desc { color: var(--mb-text-secondary); font-size: 14px; }
.scale-target { color: var(--mb-text-muted); }
.scale-actions { gap: 8px; }
.start-btn, .history-btn { height: 40px; border-radius: var(--mb-radius-sm); font-size: 14px; }
.start-btn { background: var(--mb-primary); }
.start-btn:hover { background: var(--mb-primary-dark); opacity: 1; }
.history-btn { color: var(--mb-primary); border: 1px solid var(--mb-border-strong); }
.history-btn:hover { color: var(--mb-primary-dark); background: var(--mb-primary-soft); }
@media (max-width: 760px) { .scale-list { grid-template-columns: 1fr; } }
</style>
