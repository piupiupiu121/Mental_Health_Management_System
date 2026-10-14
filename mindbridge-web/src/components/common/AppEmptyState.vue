<script setup lang="ts">
withDefaults(defineProps<{ title?: string; description?: string }>(), { title: "暂无数据", description: "" });
</script>
<template>
  <div class="app-empty-state">
    <el-empty :description="title" :image-size="72"><p v-if="description" class="app-empty-description">{{ description }}</p><slot /></el-empty>
  </div>
</template>
<style scoped>
.app-empty-state{display:flex;align-items:center;justify-content:center;min-height:180px}.app-empty-description{max-width:420px;margin:-6px auto 12px;color:var(--mb-text-muted);font-size:12px;line-height:1.6;text-align:center}
</style>