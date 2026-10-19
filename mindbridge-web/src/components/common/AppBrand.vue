<script setup lang="ts">
withDefaults(
  defineProps<{
    subtitle?: string;
    compact?: boolean;
  }>(),
  {
    subtitle: "",
    compact: false,
  },
);
</script>

<template>
  <div class="app-brand">
    <span class="app-brand-mark" aria-hidden="true">
      <svg viewBox="0 0 40 40" fill="none">
        <path d="M8 25.5h24M11.5 25.5v-5.2a8.5 8.5 0 0 1 17 0v5.2" />
        <path d="M20 12.5v13M14.5 25.5v-4M25.5 25.5v-4" />
      </svg>
    </span>
    <span v-if="!compact" class="app-brand-copy">
      <strong>MindBridge</strong>
      <small v-if="subtitle">{{ subtitle }}</small>
    </span>
  </div>
</template>

<style scoped>
.app-brand {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.app-brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  flex: 0 0 auto;
  color: #fbfaf6;
  background: var(--mb-primary);
  border-radius: 3px;
}

.app-brand-mark svg {
  width: 21px;
  height: 21px;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.app-brand-copy {
  display: flex;
  align-items: baseline;
  gap: 6px;
  min-width: 0;
}

.app-brand-copy strong {
  color: var(--mb-text);
  font-size: 14px;
  font-weight: 620;
  letter-spacing: 0.1px;
}

.app-brand-copy small {
  color: var(--mb-text-muted);
  font-size: 13px;
  white-space: nowrap;
}
</style>