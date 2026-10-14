<script setup lang="ts">
import type { Component } from "vue";

withDefaults(defineProps<{
  label: string;
  value: string | number;
  unit?: string;
  hint?: string;
  color?: string;
  icon?: Component;
}>(), { color: "#4f89c4", unit: "", hint: "" });
</script>
<template>
  <el-card shadow="never" class="app-card app-stat-card">
    <div v-if="icon" class="app-stat-icon" :style="{ color, background: `${color}18` }"><el-icon :size="22"><component :is="icon" /></el-icon></div>
    <div class="app-stat-content"><span>{{ label }}</span><strong>{{ value }}<small>{{ unit }}</small></strong><p v-if="hint">{{ hint }}</p></div>
  </el-card>
</template>
<style scoped>
.app-stat-card :deep(.el-card__body){display:flex;align-items:flex-start;gap:12px;padding:17px}.app-stat-icon{display:flex;align-items:center;justify-content:center;width:44px;height:44px;border-radius:12px;flex:0 0 auto}.app-stat-content{min-width:0}.app-stat-content>span{display:block;color:var(--mb-text-muted);font-size:13px}.app-stat-content strong{display:block;margin-top:3px;color:var(--mb-text);font-size:25px;line-height:1.2;font-variant-numeric:tabular-nums}.app-stat-content small{margin-left:3px;color:var(--mb-text-muted);font-size:12px;font-weight:400}.app-stat-content p{margin:6px 0 0;color:var(--mb-text-muted);font-size:11px;white-space:nowrap}
</style>