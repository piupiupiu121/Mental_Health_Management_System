<script setup lang="ts">
import { ref, computed, onMounted } from "vue";
import { useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import request, { type ApiResponse } from "@/api/index";

const router = useRouter();
interface EmotionRiskAssessment {
  alertTriggered: boolean;
  riskLevel: "none" | "low" | "medium" | "high";
  riskScore: number;
  reasons: string[];
  riskKeywords: string[];
  alertId?: number | null;
  alertCreated: boolean;
  userMessage: string;
}

interface EmotionCheckinResult {
  checkin: unknown;
  assessment: EmotionRiskAssessment;
}

/** 情绪类型配置 */
interface EmotionOption {
  type: string;
  emoji: string;
  label: string;
  color: string;
}

const emotions: EmotionOption[] = [
  { type: "happy",   emoji: "😊", label: "快乐", color: "#b58b3d" },
  { type: "calm",    emoji: "😌", label: "平静", color: "#4f7f65" },
  { type: "sad",     emoji: "😢", label: "难过", color: "#2f6b62" },
  { type: "anxious", emoji: "😰", label: "焦虑", color: "#a9773e" },
  { type: "angry",   emoji: "😠", label: "生气", color: "#b5443e" },
  { type: "tired",   emoji: "😴", label: "疲惫", color: "#c67a52" },
];

/** 表单数据 */
const selectedEmotion = ref("");
const intensity = ref(3);
const tags = ref("");
const diaryText = ref("");
const riskAssessment = ref<EmotionRiskAssessment | null>(null);

/** 页面状态 */
const submitting = ref(false);
const loadingRecord = ref(false);    // 正在加载今日记录
const isReadonly = ref(false);       // 是否处于只读预览状态
const hasTodayRecord = ref(false);   // 今天是否已有打卡记录
const todayRecordId = ref<number | null>(null); // 今日记录ID

const todayStr = new Date().toLocaleDateString("zh-CN", {
  year: "numeric", month: "long", day: "numeric", weekday: "long",
  timeZone: "Asia/Shanghai",
});

const canSubmit = computed(() => selectedEmotion.value !== "");

/** 获取最近一次风险判断 */
async function fetchLatestRisk() {
  try {
    const res = await request.get<ApiResponse<EmotionRiskAssessment | null>>("/api/emotion/risk/latest");
    const data = res.data.data;
    riskAssessment.value = data?.alertTriggered ? data : null;
  } catch {
    riskAssessment.value = null;
  }
}

function riskLevelLabel(level?: string) {
  if (level === "high") return "高关注";
  if (level === "medium") return "中关注";
  if (level === "low") return "低关注";
  return "持续记录";
}

async function showHighRiskGuidance() {
  await ElMessageBox.alert(
    `<div style="text-align:left;line-height:1.9">
      <p style="font-weight:600;color:#a1423b;">你的打卡显示出较明显的风险信号，平台已将你列入优先关注。</p>
      <p>请优先联系专业心理援助，不要独自承受：</p>
      <p>全国心理援助热线：<strong>400-161-9995</strong></p>
      <p>北京心理危机研究与干预中心：<strong>010-82951332</strong></p>
      <p>如遇紧急危险，请立即拨打 <strong>120</strong> 或前往就近医院急诊。</p>
    </div>`,
    "请优先照顾自己",
    { dangerouslyUseHTMLString: true, confirmButtonText: "我知道了" },
  );
}
/** 获取今日打卡记录 */
async function fetchTodayRecord() {
  loadingRecord.value = true;
  try {
    const res = await request.get("/api/emotion/today");
    const data = res.data.data;
    if (data) {
      hasTodayRecord.value = true;
      todayRecordId.value = data.id;
      selectedEmotion.value = data.emotionType || "";
      intensity.value = data.intensity ?? 3;
      tags.value = data.tags || "";
      diaryText.value = data.diaryText || "";
      isReadonly.value = true;
    } else {
      hasTodayRecord.value = false;
      isReadonly.value = false;
    }
  } catch {
    // 请求失败则保持空白表单
    hasTodayRecord.value = false;
    isReadonly.value = false;
  } finally {
    loadingRecord.value = false;
  }
}

/** 进入重新打卡编辑模式 */
function startReCheckin() {
  isReadonly.value = false;
}

/** 提交（新增或更新） */
async function handleSubmit() {
  if (!canSubmit.value) {
    ElMessage.warning("请先选择一种心情");
    return;
  }

  submitting.value = true;
  try {
    const res = await request.post<ApiResponse<EmotionCheckinResult>>("/api/emotion/checkin", {
      emotionType: selectedEmotion.value,
      intensity: intensity.value,
      tags: tags.value.trim() || "",
      diaryText: diaryText.value.trim() || "",
    });
    const assessment = res.data.data.assessment;
    riskAssessment.value = assessment?.alertTriggered ? assessment : null;

    const msg = assessment?.alertTriggered
      ? assessment.userMessage
      : hasTodayRecord.value ? "修改已保存" : "打卡成功";
    ElMessage.success({ message: msg, duration: 2400 });

    if (assessment?.riskLevel === "high") {
      await showHighRiskGuidance();
    }

    // 重新获取今日记录，回到只读预览状态
    await fetchTodayRecord();
  } catch {
    ElMessage.error("提交失败，请检查网络后重试");
  } finally {
    submitting.value = false;
  }
}

function resetForm() {
  selectedEmotion.value = "";
  intensity.value = 3;
  tags.value = "";
  diaryText.value = "";
}

function goHome() {
  router.push("/user/home");
}

function goAppointment() {
  router.push("/user/appointment");
}

onMounted(() => {
  fetchTodayRecord();
  fetchLatestRisk();
});
</script>

<template>
  <div class="checkin-page">
    <!-- 页面标题 -->
    <div class="page-header">
      <div class="header-left">
        <h1 class="page-title">今日情绪打卡</h1>
        <p class="page-date">{{ todayStr }}</p>
        <p v-if="isReadonly" class="readonly-hint">今天已记录，点击下方按钮可修改</p>
      </div>
      <el-button round size="default" @click="goHome">返回首页</el-button>
    </div>

    <section
      v-if="riskAssessment"
      :class="['risk-notice', `risk-notice--${riskAssessment.riskLevel}`]"
    >
      <div class="risk-notice-head">
        <strong>{{ riskLevelLabel(riskAssessment.riskLevel) }}</strong>
        <span v-if="riskAssessment.riskScore">关注分值 {{ riskAssessment.riskScore }}</span>
      </div>
      <p>{{ riskAssessment.userMessage }}</p>
      <ul v-if="riskAssessment.reasons.length" class="risk-reasons">
        <li v-for="reason in riskAssessment.reasons" :key="reason">{{ reason }}</li>
      </ul>
      <p class="risk-disclaimer">该判断仅用于平台服务关注，不构成医学诊断。</p>
      <div class="risk-actions">
        <el-button v-if="riskAssessment.riskLevel === 'high'" type="danger" plain @click="showHighRiskGuidance">
          查看紧急援助
        </el-button>
        <el-button v-else type="primary" plain @click="goAppointment">预约心理疏导师</el-button>
      </div>
    </section>
    <!-- 加载中 -->
    <div v-if="loadingRecord" class="loading-card">
      <el-icon class="loading-icon" :size="32"><i class="el-icon-loading"></i></el-icon>
      <span>正在加载今日记录...</span>
    </div>

    <!-- 表单卡片 -->
    <div v-else class="form-card">
      <!-- 情绪选择 -->
      <div class="form-section">
        <label class="section-label">你今天的心情怎么样？</label>
        <div class="emotion-grid">
          <div
            v-for="em in emotions"
            :key="em.type"
            class="emotion-card"
            :class="{ active: selectedEmotion === em.type }"
            :style="{
              '--active-color': em.color,
              borderColor: selectedEmotion === em.type ? em.color : '#dfe4de',
              cursor: isReadonly ? 'default' : 'pointer',
            }"
            @click="isReadonly ? null : (selectedEmotion = em.type)"
          >
            <span class="emotion-emoji">{{ em.emoji }}</span>
            <span class="emotion-label">{{ em.label }}</span>
          </div>
        </div>
      </div>

      <!-- 情绪强度 -->
      <div class="form-section">
        <label class="section-label">
          情绪强度
          <span class="intensity-hint">（{{ intensity }} 分）</span>
        </label>
        <div class="intensity-row">
          <span class="intensity-label intensity-low">微弱</span>
          <el-rate
            v-model="intensity"
            :max="5"
            :low-threshold="2"
            :high-threshold="4"
            show-score
            score-template="{value} 分"
            size="large"
            class="intensity-rate"
            :disabled="isReadonly"
          />
          <span class="intensity-label intensity-high">强烈</span>
        </div>
      </div>

      <!-- 情绪标签 -->
      <div class="form-section">
        <label class="section-label">
          情绪标签
          <span class="hint">（用逗号分隔，例如：学业,家庭,朋友）</span>
        </label>
        <el-input
          v-model="tags"
          placeholder="输入标签，用逗号分隔"
          clearable
          size="large"
          class="tags-input"
          :disabled="isReadonly"
        />
      </div>

      <!-- 日记 -->
      <div class="form-section">
        <label class="section-label">日记</label>
        <el-input
          v-model="diaryText"
          type="textarea"
          :rows="5"
          placeholder="今天发生了什么呢？（可选）"
          maxlength="500"
          show-word-limit
          resize="none"
          class="diary-textarea"
          :disabled="isReadonly"
        />
      </div>

      <!-- 按钮区 -->
      <div class="form-actions">
        <!-- 只读预览态：显示“重新打卡” -->
        <template v-if="isReadonly">
          <el-button class="submit-btn" @click="startReCheckin">
            重新打卡
          </el-button>
        </template>

        <!-- 编辑态：显示“保存修改”或“记录心情” -->
        <template v-else>
          <el-button
            class="submit-btn"
            :loading="submitting"
            :disabled="!canSubmit"
            @click="handleSubmit"
          >
            {{ hasTodayRecord ? '保存修改' : '记录心情' }}
          </el-button>
          <el-button
            v-if="selectedEmotion"
            class="reset-btn"
            @click="resetForm"
          >
            重新选择
          </el-button>
        </template>
      </div>
    </div>
  </div>
</template>

<style scoped>
.checkin-page {
  max-width: 640px;
  margin: 0 auto;
}

/* ===== 页头 ===== */
.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 24px;
  gap: 12px;
}

.header-left {
  flex: 1;
}

.page-title {
  font-size: 26px;
  font-weight: 700;
  color: #1f2d2a;
  margin: 0 0 4px;
  letter-spacing: 1px;
}

.page-date {
  font-size: 14px;
  color: #6b7973;
  margin: 0;
}

.readonly-hint {
  font-size: 14px;
  color: #2f6b62;
  margin: 6px 0 0;
}

/* ===== 加载卡片 ===== */
.loading-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: 16px;
  padding: 60px 28px;
  box-shadow: 0 2px 12px rgba(47, 107, 98, 0.06);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  color: #6b7973;
  font-size: 14px;
}

.loading-icon {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

/* ===== 表单卡片 ===== */
.form-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: 16px;
  padding: 32px 28px 28px;
  box-shadow: 0 2px 12px rgba(47, 107, 98, 0.06);
}

.form-section {
  margin-bottom: 28px;
}

.section-label {
  display: block;
  font-size: 15px;
  font-weight: 600;
  color: #1f2d2a;
  margin-bottom: 14px;
}

.hint {
  font-weight: 400;
  font-size: 14px;
  color: #6b7973;
  margin-left: 4px;
}

/* ===== 情绪选择卡片 ===== */
.emotion-grid {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.emotion-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 16px 18px 14px;
  border-radius: 14px;
  border: 2px solid #dfe4de;
  background: #fffdf9;
  cursor: pointer;
  transition: all 0.25s ease;
  min-width: 72px;
}

.emotion-card:hover {
  border-color: #c8d0dc;
  background: #e7ebe6;
  transform: translateY(-2px);
}

.emotion-card.active {
  background: #fff;
  transform: translateY(-3px) scale(1.04);
  box-shadow: 0 4px 16px rgba(47, 107, 98, 0.12);
}

.emotion-emoji {
  font-size: 32px;
  line-height: 1;
}

.emotion-label {
  font-size: 14px;
  font-weight: 600;
  color: #4f5f59;
}

.emotion-card.active .emotion-label {
  color: #1f2d2a;
}

/* ===== 情绪强度 ===== */
.intensity-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.intensity-label {
  font-size: 14px;
  color: #6b7973;
  white-space: nowrap;
  flex-shrink: 0;
}

.intensity-label.intensity-low { color: #4f7f65; }
.intensity-label.intensity-high { color: #b5443e; }

.intensity-rate {
  flex: 1;
}

.intensity-rate :deep(.el-rate__item) {
  font-size: 24px;
}

/* ===== 标签输入 ===== */
.tags-input :deep(.el-input__wrapper) {
  border-radius: 10px;
  box-shadow: 0 0 0 1px #dfe4de inset;
}

.tags-input :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #b8cce0 inset;
}

.tags-input :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 2px #2f6b62 inset;
}

/* ===== 日记 ===== */
.diary-textarea :deep(.el-textarea__inner) {
  border-radius: 10px;
  box-shadow: 0 0 0 1px #dfe4de inset;
  padding: 12px 14px;
  font-size: 14px;
  line-height: 1.7;
}

.diary-textarea :deep(.el-textarea__inner:focus) {
  box-shadow: 0 0 0 2px #2f6b62 inset;
}

/* ===== 按钮 ===== */
.form-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-top: 4px;
}

.submit-btn {
  flex: 1;
  height: 46px;
  border-radius: 24px;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 3px;
  color: #fff;
  background: var(--mb-primary);
  border: none;
  transition: all 0.3s ease;
}

.submit-btn:hover {
  transform: translateY(-1px);
  box-shadow: 0 6px 20px rgba(47, 107, 98, 0.30);
  opacity: 0.93;
  color: #fff;
}

.submit-btn.is-disabled {
  background: #c8d0dc;
  opacity: 0.7;
}

.submit-btn.is-disabled:hover {
  transform: none;
  box-shadow: none;
  opacity: 0.7;
}

.reset-btn {
  border-radius: 24px;
  height: 46px;
  padding: 0 28px;
  font-size: 14px;
  color: #6b7973;
  border: 1px solid #dfe4de;
  background: transparent;
}

.reset-btn:hover {
  color: #2f6b62;
  border-color: #2f6b62;
}

/* ===== 响应式 ===== */
@media (max-width: 480px) {
  .form-card {
    padding: 24px 16px 20px;
  }

  .emotion-card {
    min-width: 60px;
    padding: 12px 12px 10px;
  }

  .emotion-emoji {
    font-size: 26px;
  }

  .page-title {
    font-size: 22px;
  }
}

/* Final visual pass */
.checkin-page { max-width: 760px; }
.page-header { align-items: flex-end; padding-bottom: 18px; border-bottom: 1px solid var(--mb-border); }
.page-title { font-size: 24px; font-weight: 650; letter-spacing: -0.3px; }
.page-date { color: var(--mb-text-muted); }
.readonly-hint { color: var(--mb-primary); }
.loading-card, .form-card { border: 1px solid var(--mb-border); border-radius: var(--mb-radius-lg); background: var(--mb-card); box-shadow: none; }
.form-card { padding: 28px 30px; }
.form-section { margin-bottom: 0; padding: 0 0 26px; }
.form-section + .form-section { margin-top: 26px; padding-top: 26px; border-top: 1px solid var(--mb-border); }
.section-label { color: var(--mb-text); font-size: 14px; font-weight: 600; }
.emotion-grid { gap: 8px; }
.emotion-card { min-width: 82px; padding: 14px 16px 12px; border-width: 1px; border-radius: 8px; background: var(--mb-surface-muted); }
.emotion-card:hover { border-color: var(--mb-border-strong); background: var(--mb-surface-muted); transform: none; }
.emotion-card.active { background: var(--mb-primary-soft); transform: none; box-shadow: none; }
.emotion-emoji { font-size: 28px; }
.emotion-label { color: var(--mb-text-secondary); }
.emotion-card.active .emotion-label { color: var(--mb-primary-dark); }
.intensity-label { color: var(--mb-text-muted); }
.intensity-label.intensity-low { color: var(--mb-success); }
.intensity-label.intensity-high { color: var(--mb-danger); }
.tags-input :deep(.el-input__wrapper), .diary-textarea :deep(.el-textarea__inner) { border-radius: 6px; box-shadow: 0 0 0 1px var(--mb-border) inset; }
.tags-input :deep(.el-input__wrapper.is-focus), .diary-textarea :deep(.el-textarea__inner:focus) { box-shadow: 0 0 0 2px rgba(47, 107, 98, 0.22) inset; }
.form-actions { padding-top: 2px; }
.submit-btn { height: 44px; border-radius: var(--mb-radius-sm); letter-spacing: 1px; background: var(--mb-primary); }
.submit-btn:hover { transform: none; box-shadow: none; opacity: 1; background: var(--mb-primary-dark); }
.reset-btn { height: 44px; border-radius: var(--mb-radius-sm); color: var(--mb-text-secondary); border-color: var(--mb-border); }
.reset-btn:hover { color: var(--mb-primary); border-color: var(--mb-primary); background: var(--mb-primary-soft); }
@media (max-width: 480px) { .form-card { padding: 22px 16px; } .emotion-card { min-width: 72px; } }
/* Emotion risk feedback */
.risk-notice {
  padding: 15px 16px;
  border: 1px solid var(--mb-border);
  border-left: 3px solid var(--mb-primary);
  border-radius: var(--mb-radius);
  background: var(--mb-card);
}

.risk-notice--low {
  border-left-color: var(--mb-primary);
  background: #f4f8f5;
}

.risk-notice--medium {
  border-left-color: var(--mb-warning);
  background: #faf5ed;
}

.risk-notice--high {
  border-left-color: var(--mb-danger);
  background: #fbf1ef;
}

.risk-notice-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.risk-notice-head strong {
  color: var(--mb-text);
  font-size: 14px;
}

.risk-notice-head span {
  color: var(--mb-text-muted);
  font-size: 11px;
}

.risk-notice > p {
  margin-top: 7px;
  color: var(--mb-text-secondary);
  font-size: 13px;
  line-height: 1.7;
}

.risk-reasons {
  margin: 9px 0 0;
  padding-left: 18px;
  color: var(--mb-text-secondary);
  font-size: 12px;
  line-height: 1.75;
}

.risk-disclaimer {
  color: var(--mb-text-muted) !important;
  font-size: 11px !important;
}

.risk-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 8px;
}
</style>
