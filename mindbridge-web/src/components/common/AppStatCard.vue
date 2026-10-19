<script setup lang="ts">
import type { Component } from "vue";

withDefaults(
  defineProps<{
    label: string;
    value: string | number;
    unit?: string;
    hint?: string;
    delta?: string;
    deltaTone?: "up" | "down" | "neutral";
    color?: string;
    icon?: Component;
  }>(),
  {
    unit: "",
    hint: "",
    delta: "",
    deltaTone: "neutral",
    color: "var(--mb-primary)",
    icon: undefined,
  },
);
</script>

<template>
  <article :class="['app-stat-card', { 'app-stat-card--with-icon': icon }]">
    <div v-if="icon" class="app-stat-icon" :style="{ color }">
      <el-icon :size="16"><component :is="icon" /></el-icon>
    </div>
    <div class="app-stat-content">
      <span class="app-stat-label">{{ label }}</span>
      <div class="app-stat-value-row">
        <strong>{{ value }}<small v-if="unit">{{ unit }}</small></strong>
        <span v-if="delta" :class="['app-stat-delta', `app-stat-delta--${deltaTone}`]">{{ delta }}</span>
      </div>
      <p v-if="hint">{{ hint }}</p>
    </div>
  </article>
</template>

<style scoped>
.app-stat-card {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  min-width: 0;
  padding: 12px 0 13px;
  border-top: 1px solid var(--mb-border-strong);
  background: transparent;
}

.app-stat-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  margin-top: 1px;
  flex: 0 0 auto;
}

.app-stat-content {
  min-width: 0;
}

.app-stat-label {
  display: block;
  color: var(--mb-text-muted);
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.4px;
  line-height: 1.4;
}

.app-stat-value-row {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-top: 2px;
}

.app-stat-value-row strong {
  display: block;
  color: var(--mb-text);
  font-size: 24px;
  font-weight: 580;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
}

.app-stat-value-row small {
  margin-left: 2px;
  color: var(--mb-text-muted);
  font-size: 13px;
  font-weight: 400;
}

.app-stat-delta {
  font-size: 13px;
  font-weight: 550;
  white-space: nowrap;
}

.app-stat-delta--up {
  color: var(--mb-success);
}

.app-stat-delta--down {
  color: var(--mb-danger);
}

.app-stat-delta--neutral {
  color: var(--mb-text-muted);
}

.app-stat-card p {
  margin: 4px 0 0;
  overflow: hidden;
  color: var(--mb-text-muted);
  font-size: 13px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>