<script setup lang="ts">
import { computed } from "vue";
import { CircleCheckFilled, CircleCloseFilled, InfoFilled, WarningFilled } from "@element-plus/icons-vue";

type BannerTone = "info" | "success" | "warning" | "danger";

const props = withDefaults(
  defineProps<{
    tone?: BannerTone;
    title: string;
    description?: string;
    dismissible?: boolean;
  }>(),
  {
    tone: "info",
    description: "",
    dismissible: false,
  },
);

defineEmits<{ dismiss: [] }>();

const icon = computed(() => {
  if (props.tone === "success") return CircleCheckFilled;
  if (props.tone === "warning") return WarningFilled;
  if (props.tone === "danger") return CircleCloseFilled;
  return InfoFilled;
});
</script>

<template>
  <div :class="['app-feedback-banner', `app-feedback-banner--${tone}`]" role="status">
    <span class="app-feedback-icon" aria-hidden="true"><el-icon><component :is="icon" /></el-icon></span>
    <div class="app-feedback-copy">
      <strong>{{ title }}</strong>
      <p v-if="description">{{ description }}</p>
      <slot />
    </div>
    <div v-if="$slots.actions" class="app-feedback-actions"><slot name="actions" /></div>
    <button v-if="dismissible" type="button" class="app-feedback-dismiss" aria-label="关闭提示" @click="$emit('dismiss')">×</button>
  </div>
</template>

<style scoped>
.app-feedback-banner {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  padding: 9px 0 9px 11px;
  border-left: 2px solid currentColor;
  color: #526e78;
  font-size: 13px;
}

.app-feedback-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 16px;
  height: 16px;
  flex: 0 0 auto;
  font-size: 14px;
}

.app-feedback-copy {
  flex: 1;
  min-width: 0;
}

.app-feedback-copy strong {
  display: block;
  color: currentColor;
  font-size: 13px;
  font-weight: 620;
}

.app-feedback-copy p {
  margin: 3px 0 0;
  color: inherit;
  font-size: 13px;
  line-height: 1.55;
  opacity: 0.9;
}

.app-feedback-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 0 0 auto;
}

.app-feedback-dismiss {
  width: 22px;
  height: 22px;
  flex: 0 0 auto;
  border: 0;
  border-radius: 2px;
  color: inherit;
  background: transparent;
  font-size: 16px;
  line-height: 1;
  cursor: pointer;
}

.app-feedback-banner--info {
  color: #526e78;
}

.app-feedback-banner--success {
  color: var(--mb-success);
}

.app-feedback-banner--warning {
  color: var(--mb-warning);
}

.app-feedback-banner--danger {
  color: var(--mb-danger);
}
</style>