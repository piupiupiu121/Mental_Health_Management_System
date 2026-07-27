<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from "vue";
import { useRouter, useRoute } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import { getQuestions, submitAssessment } from "@/api/assessment";

const router = useRouter();
const route = useRoute();

const scaleType = ref<string>(String(route.params.scaleType || "PHQ-9"));
const questions = ref<any[]>([]);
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

function selectAnswer(questionId: number, value: number) {
  answers.value[questionId] = value;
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
              v-for="opt in JSON.parse(q.options || '[]')"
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
  color: #6c9bcf;
}

.loading-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: 16px;
  padding: 60px 28px;
  text-align: center;
  color: #8a9aac;
  font-size: 14px;
}

.question-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: 16px;
  padding: 28px 28px 24px;
  box-shadow: 0 2px 12px rgba(108, 155, 207, 0.06);
}

.progress-section {
  margin-bottom: 12px;
}

.progress-label {
  font-size: 13px;
  color: #8a9aac;
  margin-bottom: 6px;
  text-align: right;
}

.timer-label {
  font-size: 13px;
  color: #a0b0c0;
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
  background: #fafbfc;
  border: 1px solid #e8ecf1;
}

.question-text {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
  line-height: 1.7;
  margin: 0 0 14px;
}

.q-num {
  color: #6c9bcf;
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
  border: 1.5px solid #e0e8f0;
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
  border-color: #c0c4cc;
  background-color: #fff;
}

/* 悬停整体效果 */
.option-radio:hover {
  border-color: #6c9bcf;
  background: #f5f9ff;
}

/* 选中状态的整体样式 */
.option-radio.is-checked {
  border-color: #6c9bcf;
  background: #e8f4fd;
}

/* 选中后圆圈变为实心蓝色 */
.option-radio.is-checked :deep(.el-radio__inner) {
  border-color: #6c9bcf;
  background-color: #6c9bcf;
}

/* 选中后文字加粗 */
.option-radio.is-checked :deep(.el-radio__label) {
  font-size: 15px;
  font-weight: 600;
  color: #2c3e50;
}

/* 默认文字样式 */
.option-radio :deep(.el-radio__label) {
  font-size: 15px;
  color: #303133;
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
  background: linear-gradient(135deg, #6c9bcf 0%, #7dcea0 100%);
  border: none;
}

.submit-btn:hover {
  opacity: 0.93;
  color: #fff;
}

/* 禁用状态保持可见，且悬停不消失 */
.submit-btn.is-disabled,
.submit-btn:disabled {
  background: linear-gradient(135deg, #6c9bcf 0%, #7dcea0 100%);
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
</style>
