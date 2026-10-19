<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { Check, Refresh } from "@element-plus/icons-vue";
import { ElMessage } from "element-plus";
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import AppButton from "@/components/common/AppButton.vue";
import AppField from "@/components/common/AppField.vue";
import AppFeedbackBanner from "@/components/common/AppFeedbackBanner.vue";
import { getAdminSystemConfigs, updateAdminSystemConfigs } from "@/api/admin";
import type { AdminSystemConfig } from "@/api/admin";

const loading = ref(false);
const saving = ref(false);
const loadError = ref("");
const saveError = ref("");
const configs = ref<AdminSystemConfig[]>([]);
const form = reactive<Record<string, string>>({});
const labels: Record<string, string> = {
  "alert.sla.high": "高风险响应时限（小时）",
  "alert.sla.medium": "中风险响应时限（小时）",
  "alert.sla.low": "低风险响应时限（小时）",
  "report.export.maxRows": "单次报表最大导出行数",
  "knowledge.sync.batchSize": "知识库同步批量大小",
  "system.hotline": "心理援助热线",
  "emotion.alert.windowDays": "情绪趋势判断窗口（天）",
  "emotion.alert.high.severeIntensity": "高风险强度阈值",
  "emotion.alert.high.consecutiveSevere": "高风险连续天数",
  "emotion.alert.high.negativeDays": "高风险负面天数",
  "emotion.alert.high.avgIntensity": "高风险平均强度",
  "emotion.alert.medium.intensity": "中风险单次强度",
  "emotion.alert.medium.consecutiveStrong": "中风险连续天数",
  "emotion.alert.medium.negativeDays": "中风险负面天数",
  "emotion.alert.low.intensity": "低风险单次强度",
  "emotion.alert.low.negativeDays": "低风险负面天数",
  "emotion.alert.cooldownHours": "预警冷却时间（小时）",
};

async function loadData() {
  loading.value = true;
  loadError.value = "";
  try {
    const res = await getAdminSystemConfigs();
    if (res.code === 200 && res.data) {
      configs.value = res.data;
      res.data.forEach((item) => {
        form[item.configKey] = item.configValue || "";
      });
    }
  } catch {
    loadError.value = "系统参数加载失败，请检查网络或稍后重试。";
  } finally {
    loading.value = false;
  }
}

async function save() {
  saving.value = true;
  saveError.value = "";
  try {
    await updateAdminSystemConfigs({ ...form });
    ElMessage.success("系统配置已保存");
    await loadData();
  } catch {
    saveError.value = "配置保存失败，当前修改尚未生效。";
  } finally {
    saving.value = false;
  }
}

onMounted(loadData);
</script>

<template>
  <div v-loading="loading" class="page">
    <AppPageHeader title="系统配置" subtitle="维护预警时限、情绪判断阈值、报表导出和知识库同步等运行参数。">
      <template #actions>
        <AppButton :disabled="loading" @click="loadData">
          <template #prefix><el-icon><Refresh /></el-icon></template>
          刷新
        </AppButton>
        <AppButton variant="primary" :loading="saving" @click="save">
          <template #prefix><el-icon><Check /></el-icon></template>
          保存配置
        </AppButton>
      </template>
    </AppPageHeader>

    <AppFeedbackBanner
      v-if="loadError"
      class="page-feedback"
      tone="danger"
      title="配置读取失败"
      :description="loadError"
    >
      <template #actions>
        <AppButton size="sm" @click="loadData">重新加载</AppButton>
      </template>
    </AppFeedbackBanner>

    <AppFeedbackBanner
      v-if="saveError"
      class="page-feedback"
      tone="warning"
      title="配置未保存"
      :description="saveError"
      dismissible
      @dismiss="saveError = ''"
    />

    <section class="config-surface">
      <header class="section-head">
        <div>
          <h2>运行参数</h2>
          <p>修改后会影响后续预警计时、情绪风险判断、报表导出和知识库同步任务。</p>
        </div>
        <span class="section-meta">{{ configs.length }} 项配置</span>
      </header>

      <el-form label-position="top" class="config-form">
        <div class="config-grid">
          <AppField
            v-for="item in configs"
            :key="item.configKey"
            :label="labels[item.configKey] || item.configKey"
            :hint="item.description || item.configKey"
          >
            <el-input v-model="form[item.configKey]" />
          </AppField>
        </div>
      </el-form>
    </section>
  </div>
</template>

<style scoped>
.page {
  max-width: 1180px;
  margin: 0 auto;
}

.page-feedback {
  margin-bottom: 12px;
}

.config-surface {
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius-lg);
  background: var(--mb-card);
}

.section-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 18px;
  border-bottom: 1px solid var(--mb-border);
}

.section-head h2 {
  margin: 0;
  color: var(--mb-text);
  font-size: 15px;
  font-weight: 600;
}

.section-head p {
  margin: 5px 0 0;
  color: var(--mb-text-muted);
  font-size: 13px;
  line-height: 1.6;
}

.section-meta {
  flex: 0 0 auto;
  color: var(--mb-text-muted);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}

.config-form {
  padding: 20px 18px 2px;
}

.config-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 24px;
}

@media (max-width: 760px) {
  .config-grid {
    grid-template-columns: 1fr;
  }

  .section-head {
    flex-direction: column;
  }
}
</style>
