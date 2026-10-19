<script setup lang="ts">
import { useId } from "vue";

withDefaults(
  defineProps<{
    label: string;
    hint?: string;
    error?: string;
    required?: boolean;
    prop?: string;
    counter?: string;
  }>(),
  {
    hint: "",
    error: "",
    required: false,
    prop: "",
    counter: "",
  },
);

const fieldId = useId();
</script>

<template>
  <el-form-item
    :label="label"
    :prop="prop || undefined"
    :error="error || undefined"
    :required="required"
    class="app-field"
  >
    <div class="app-field-control">
      <slot />
      <div v-if="hint || counter" class="app-field-meta">
        <p v-if="hint" :id="`${fieldId}-hint`" class="app-field-hint">{{ hint }}</p>
        <span v-if="counter" class="app-field-counter">{{ counter }}</span>
      </div>
    </div>
  </el-form-item>
</template>

<style scoped>
.app-field {
  margin-bottom: 16px;
}

.app-field :deep(.el-form-item__label) {
  padding-bottom: 5px;
  color: var(--mb-text-muted);
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.45px;
  line-height: 1.4;
}

.app-field-control {
  width: 100%;
  min-width: 0;
}

.app-field-meta {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-top: 5px;
}

.app-field-hint {
  margin: 0;
  color: var(--mb-text-muted);
  font-size: 13px;
  line-height: 1.5;
}

.app-field-counter {
  flex: 0 0 auto;
  color: var(--mb-text-muted);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}
</style>