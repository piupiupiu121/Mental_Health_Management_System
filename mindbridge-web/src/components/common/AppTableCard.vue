<script setup lang="ts">
withDefaults(defineProps<{ hint?: string }>(), {
  hint: "表格支持左右滑动，建议在桌面端完成批量操作。",
});
</script>
<template>
  <div class="app-table-shell">
    <div class="app-mobile-table-hint">{{ hint }}</div>
    <el-card shadow="never" class="app-card app-table-card"><slot /></el-card>
  </div>
</template>