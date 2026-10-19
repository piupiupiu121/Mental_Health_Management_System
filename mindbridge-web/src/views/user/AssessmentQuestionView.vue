<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from "vue";
import { useRouter, useRoute } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import { getQuestions, submitAssessment } from "@/api/assessment";

const router = useRouter();
const route = useRoute();

const scaleType = ref<string>(String(route.params.scaleType || "PHQ-9"));
interface QuestionOption {
  text: string;
  score: number;
}

interface AssessmentQuestion {
  id: number;
  questionText: string;
  options: string;
}

const questions = ref<AssessmentQuestion[]>([]);
const answers = ref<Record<number, number>>({});
const loading = ref(false);
const submitting = ref(false);
const startTime = ref(Date.now());
const elapsed = ref(0);
let timer: ReturnType<typeof setInterval> | null = null;

const total = computed(() => questions.value.length);
const answeredCount = computed(() => Object.keys(answers.value).length);
const progress = computed(() =>
  total.value > 0 ? Math.round((answeredCount.value / total.value) * 100) : 0
);

async function fetchQuestions() {
  loading.value = true;
  try {
    const res = await getQuestions(scaleType.value);
    questions.value = res.data.data || [];
    if (questions.value.length === 0) {
      ElMessage.warning("暂无题目数据");
    }
  } catch {
    ElMessage.error("加载题目失败");
  } finally {
    loading.value = false;
  }
}

function parseOptions(options: string): QuestionOption[] {
  try {
    const parsed: unknown = JSON.parse(options);
    return Array.isArray(parsed) ? (parsed as QuestionOption[]) : [];
  } catch {
    return [];
  }
}
function buildAnswers(): Array<Record<string, number>> {
  return questions.value.map((q) => ({
    questionId: q.id,
    score: answers.value[q.id] ?? 0,
  }));
}

async function handleSubmit() {
  if (answeredCount.value < total.value) {
    await ElMessageBox.alert("测试未完成，请全部答完后提交", "提示", {
      confirmButtonText: "确定",
    });
    return;
  }

  submitting.value = true;
  try {
    const completionTime = Math.floor((Date.now() - startTime.value) / 1000);
    const res = await submitAssessment({
      scaleType: scaleType.value,
      answers: buildAnswers(),
      completionTime,
    });
    const recordId = res.data.data?.id;
    ElMessage.success("测评提交成功！");
    router.push(`/user/assessment/result/${recordId}`);
  } catch {
    ElMessage.error("提交失败，请稍后重试");
  } finally {
    submitting.value = false;
  }
}

async function goBack() {
  if (answeredCount.value < total.value) {
    try {
      await ElMessageBox.confirm("测试未完成，是否要离开测评？", "确认离开", {
        confirmButtonText: "离开",
        cancelButtonText: "继续完成",
        confirmButtonClass: "el-button--danger",
        cancelButtonClass: "el-button--default",
        distinguishCancelAndClose: true,
      });
      // 点击“离开”则返回
      router.push("/user/assessment");
    } catch {
      // 点击“继续完成”或关闭弹窗，留在当前页面
    }
  } else {
    router.push("/user/assessment");
  }
}

onMounted(() => {
  fetchQuestions();
  timer = setInterval(() => {
    elapsed.value = Math.floor((Date.now() - startTime.value) / 1000);
  }, 1000);
});

onUnmounted(() => {
  if (timer) clearInterval(timer);
});
</script>

<template>
  <div class="question-page">
    <div class="page-header">
      <el-button round size="default" @click="goBack">← 返回</el-button>
      <span class="scale-type-badge">{{ scaleType }}</span>
    </div>

    <div v-if="loading" class="loading-card">
      <span>正在加载题目...</span>
    </div>

    <div v-else class="question-card">
      <div class="progress-section">
        <div class="progress-label">进度 {{ answeredCount }} / {{ total }}</div>
        <el-progress :percentage="progress" :stroke-width="8" :show-text="false" />
      </div>

      <div class="timer-label">
        用时：{{ Math.floor(elapsed / 60) }}:{{ String(elapsed % 60).padStart(2, "0") }}
      </div>

      <div class="questions-list">
        <div v-for="(q, index) in questions" :key="q.id" class="question-item">
          <p class="question-text">
            <span class="q-num">{{ index + 1 }}.</span>{{ q.questionText }}
          </p>
          <el-radio-group v-model="answers[q.id]" class="option-group">
            <el-radio
              v-for="opt in parseOptions(q.options)"
              :key="opt.score"
              :value="opt.score"
              class="option-radio"
            >
              {{ opt.text }}
            </el-radio>
          </el-radio-group>
        </div>
      </div>

      <div class="submit-area">
        <el-button
          class="submit-btn"
          :loading="submitting"
          :disabled="answeredCount < total"
          @click="handleSubmit"
        >
          提交测评
        </el-button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.question-page {
  max-width: 720px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 20px;
}

.scale-type-badge {
  font-size: 14px;
  font-weight: 700;
  color: #2f6b62;
}

.loading-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: 16px;
  padding: 60px 28px;
  text-align: center;
  color: #6b7973;
  font-size: 14px;
}

.question-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: 16px;
  padding: 28px 28px 24px;
  box-shadow: 0 2px 12px rgba(47, 107, 98, 0.06);
}

.progress-section {
  margin-bottom: 12px;
}

.progress-label {
  font-size: 14px;
  color: #6b7973;
  margin-bottom: 6px;
  text-align: right;
}

.timer-label {
  font-size: 14px;
  color: #6b7973;
  text-align: right;
  margin-bottom: 24px;
}

.questions-list {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.question-item {
  padding: 20px;
  border-radius: 12px;
  background: #fffdf9;
  border: 1px solid #dfe4de;
}

.question-text {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d2a;
  line-height: 1.7;
  margin: 0 0 14px;
}

.q-num {
  color: #2f6b62;
  margin-right: 4px;
}

/* 选项组：纵向排列，每个选项独占一行 */
.option-group {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

/* 单个选项按钮：保留自定义卡片样式，同时保留原生圆圈 */
.option-radio {
  display: flex;
  align-items: center;
  width: 100%;
  margin-right: 0;
  border-radius: 8px;
  padding: 12px 16px;
  border: 1.5px solid #dfe4de;
  background: #fff;
  transition: all 0.2s;
  box-sizing: border-box;
  cursor: pointer;
}

/* 确保原生 radio 圆圈可见 */
.option-radio :deep(.el-radio__input) {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  margin-right: 8px;
}

/* 未选中时圆圈空心样式 */
.option-radio :deep(.el-radio__inner) {
  border-color: #8a9691;
  background-color: #fff;
}

/* 悬停整体效果 */
.option-radio:hover {
  border-color: #2f6b62;
  background: #f7f4ed;
}

/* 选中状态的整体样式 */
.option-radio.is-checked {
  border-color: #2f6b62;
  background: #dfeae5;
}

/* 选中后圆圈变为实心蓝色 */
.option-radio.is-checked :deep(.el-radio__inner) {
  border-color: #2f6b62;
  background-color: #2f6b62;
}

/* 选中后文字加粗 */
.option-radio.is-checked :deep(.el-radio__label) {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d2a;
}

/* 默认文字样式 */
.option-radio :deep(.el-radio__label) {
  font-size: 15px;
  color: #1f2d2a;
  line-height: 1.6;
  word-break: break-word;
  white-space: normal;
  padding-left: 4px;
}

.submit-area {
  margin-top: 28px;
}

.submit-btn {
  width: 100%;
  height: 48px;
  border-radius: 24px;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 2px;
  color: #fff;
  background: var(--mb-primary);
  border: none;
}

.submit-btn:hover {
  opacity: 0.93;
  color: #fff;
}

/* 禁用状态保持可见，且悬停不消失 */
.submit-btn.is-disabled,
.submit-btn:disabled {
  background: var(--mb-primary);
  opacity: 0.55;
  cursor: not-allowed;
  color: #fff;
}

.submit-btn.is-disabled:hover,
.submit-btn:disabled:hover {
  opacity: 0.55;
  color: #fff;
}

@media (max-width: 480px) {
  .question-card {
    padding: 20px 16px;
  }
}

/* Final visual pass */
.question-page { max-width: 780px; }
.page-header { justify-content: space-between; padding-bottom: 18px; border-bottom: 1px solid var(--mb-border); }
.scale-type-badge { padding: 5px 8px; border-radius: 4px; color: var(--mb-primary-dark); background: var(--mb-primary-soft); font-size: 13px; font-weight: 600; }
.loading-card, .question-card { border: 1px solid var(--mb-border); border-radius: var(--mb-radius-lg); background: var(--mb-card); box-shadow: none; }
.question-card { padding: 26px 28px; }
.progress-label, .timer-label { color: var(--mb-text-muted); }
.questions-list { gap: 14px; }
.question-item { padding: 18px; border: 1px solid var(--mb-border); border-radius: 8px; background: var(--mb-surface-muted); }
.question-text { color: var(--mb-text); font-size: 14px; font-weight: 600; }
.q-num { color: var(--mb-primary); }
.option-group { gap: 8px; }
.option-radio { padding: 11px 13px; border: 1px solid var(--mb-border); border-radius: 6px; background: var(--mb-card); }
.option-radio:hover { border-color: var(--mb-primary); background: var(--mb-primary-soft); }
.option-radio.is-checked { border-color: var(--mb-primary); background: var(--mb-primary-soft); }
.option-radio.is-checked :deep(.el-radio__inner) { border-color: var(--mb-primary); background-color: var(--mb-primary); }
.option-radio.is-checked :deep(.el-radio__label) { color: var(--mb-primary-dark); }
.option-radio :deep(.el-radio__label) { color: var(--mb-text-secondary); font-size: 14px; }
.submit-btn { height: 44px; border-radius: var(--mb-radius-sm); letter-spacing: 1px; background: var(--mb-primary); }
.submit-btn:hover { background: var(--mb-primary-dark); opacity: 1; }
.submit-btn.is-disabled, .submit-btn:disabled { background: var(--mb-primary); }
@media (max-width: 480px) { .question-card { padding: 20px 16px; } .page-header { align-items: flex-start; } }
</style>
