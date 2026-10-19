<script setup lang="ts">
type StatusTone = "neutral" | "info" | "primary" | "success" | "warning" | "danger";

withDefaults(
  defineProps<{
    label?: string;
    tone?: StatusTone;
    size?: "sm" | "md";
    dot?: boolean;
  }>(),
  {
    label: "",
    tone: "neutral",
    size: "md",
    dot: true,
  },
);
</script>

<template>
  <span :class="['app-status-badge', `app-status-badge--${tone}`, `app-status-badge--${size}`]">
    <span v-if="dot" class="app-status-badge-dot" aria-hidden="true" />
    <span><slot>{{ label }}</slot></span>
  </span>
</template>

<style scoped>
.app-status-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  width: fit-content;
  max-width: 100%;
  color: var(--mb-text-muted);
  font-weight: 550;
  line-height: 1.35;
  white-space: nowrap;
}

.app-status-badge--sm {
  font-size: 13px;
}

.app-status-badge--md {
  font-size: 13px;
}

.app-status-badge-dot {
  width: 4px;
  height: 4px;
  flex: 0 0 auto;
  border-radius: 50%;
  background: currentColor;
}

.app-status-badge--neutral {
  color: var(--mb-text-muted);
}

.app-status-badge--info {
  color: #526e78;
}

.app-status-badge--primary {
  color: var(--mb-primary);
}

.app-status-badge--success {
  color: var(--mb-success);
}

.app-status-badge--warning {
  color: var(--mb-warning);
}

.app-status-badge--danger {
  color: var(--mb-danger);
}
</style>