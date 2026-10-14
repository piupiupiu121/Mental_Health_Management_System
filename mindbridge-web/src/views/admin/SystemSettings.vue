<script setup lang="ts">
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import { onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import { Refresh, Check } from "@element-plus/icons-vue";
import { getAdminSystemConfigs, updateAdminSystemConfigs } from "@/api/admin";
import type { AdminSystemConfig } from "@/api/admin";

const loading = ref(false);
const saving = ref(false);
const configs = ref<AdminSystemConfig[]>([]);
const form = reactive<Record<string, string>>({});
const labels: Record<string, string> = {
  "alert.sla.high": "高风险响应时限（小时）",
  "alert.sla.medium": "中风险响应时限（小时）",
  "alert.sla.low": "低风险响应时限（小时）",
  "report.export.maxRows": "单次报表最大导出行数",
  "knowledge.sync.batchSize": "知识库同步批量大小",
  "system.hotline": "心理援助热线",
};
async function loadData() {
  loading.value = true;
  try {
    const res = await getAdminSystemConfigs();
    if (res.code === 200 && res.data) {
      configs.value = res.data;
      res.data.forEach((item) => { form[item.configKey] = item.configValue || ""; });
    }
  } finally { loading.value = false; }
}
async function save() {
  saving.value = true;
  try { await updateAdminSystemConfigs({ ...form }); ElMessage.success("系统配置已保存"); await loadData(); }
  finally { saving.value = false; }
}
onMounted(loadData);
</script><template>
  <div v-loading="loading" class="page">
    <AppPageHeader title="系统配置" subtitle="维护预警时限、报表导出和知识库同步等运行参数。"><template #actions><el-button :icon="Refresh" @click="loadData">刷新</el-button><el-button type="primary" :icon="Check" :loading="saving" @click="save">保存配置</el-button></template></AppPageHeader>
    <el-card shadow="never" class="config-card">
      <el-form label-position="top">
        <div class="config-grid">
          <div v-for="item in configs" :key="item.configKey" class="config-item">
            <label>{{ labels[item.configKey] || item.configKey }}</label>
            <el-input v-model="form[item.configKey]" />
            <p>{{ item.description || item.configKey }}</p>
          </div>
        </div>
      </el-form>
    </el-card>
  </div>
</template>
<style scoped>
.page{max-width:1200px;margin:0 auto}.page-head{display:flex;justify-content:space-between;align-items:flex-end;margin-bottom:15px}.page-head h2{margin:0}.page-head p{margin:7px 0 0;color:#8494a6;font-size:13px}.actions{display:flex;gap:10px}.config-card{border:1px solid #e8eff5;border-radius:14px;box-shadow:0 4px 16px rgba(41,73,104,.045)}.config-card :deep(.el-card__body){padding:22px}.config-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:18px 24px}.config-item label{display:block;margin-bottom:7px;color:#334b63;font-size:14px;font-weight:600}.config-item p{margin:7px 0 0;color:#96a4b2;font-size:12px}@media(max-width:760px){.page-head{flex-direction:column;align-items:flex-start;gap:10px}.config-grid{grid-template-columns:1fr}}
</style>