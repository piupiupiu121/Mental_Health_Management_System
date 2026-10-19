<script setup lang="ts">
import { computed } from "vue";
import { InfoFilled, WarningFilled } from "@element-plus/icons-vue";
import AppButton from "./AppButton.vue";

type DialogTone = "primary" | "warning" | "danger";

const props = withDefaults(
  defineProps<{
    modelValue: boolean;
    title: string;
    description?: string;
    confirmText?: string;
    cancelText?: string;
    tone?: DialogTone;
    loading?: boolean;
    width?: string;
  }>(),
  {
    description: "",
    confirmText: "确认",
    cancelText: "取消",
    tone: "primary",
    loading: false,
    width: "420px",
  },
);

const emit = defineEmits<{
  "update:modelValue": [value: boolean];
  confirm: [];
}>();

const icon = computed(() => (props.tone === "primary" ? InfoFilled : WarningFilled));
const confirmVariant = computed(() => (props.tone === "danger" ? "danger" : "primary"));
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :width="width"
    :close-on-click-modal="!loading"
    :close-on-press-escape="!loading"
    :show-close="!loading"
    class="app-confirm-dialog"
    append-to-body
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div :class="['app-confirm-content', `app-confirm-content--${tone}`]">
      <span class="app-confirm-icon" aria-hidden="true"><el-icon><component :is="icon" /></el-icon></span>
      <div>
        <h2>{{ title }}</h2>
        <p v-if="description">{{ description }}</p>
        <slot />
      </div>
    </div>
    <template #footer>
      <AppButton variant="secondary" :disabled="loading" @click="emit('update:modelValue', false)">{{ cancelText }}</AppButton>
      <AppButton :variant="confirmVariant" :loading="loading" @click="emit('confirm')">{{ confirmText }}</AppButton>
    </template>
  </el-dialog>
</template>

<style scoped>
.app-confirm-content {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 4px 0 6px;
}

.app-confirm-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  flex: 0 0 auto;
  color: var(--mb-primary);
  font-size: 16px;
}

.app-confirm-content--warning .app-confirm-icon {
  color: var(--mb-warning);
}

.app-confirm-content--danger .app-confirm-icon {
  color: var(--mb-danger);
}

.app-confirm-content h2 {
  margin: 0;
  color: var(--mb-text);
  font-size: 16px;
  font-weight: 620;
}

.app-confirm-content p {
  margin: 7px 0 0;
  color: var(--mb-text-secondary);
  font-size: 13px;
  line-height: 1.65;
}
</style>