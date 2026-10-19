<script setup lang="ts">
import { computed } from "vue";
import { Document, Lock, Search, Warning, CircleCheck } from "@element-plus/icons-vue";

type EmptyVariant = "no-data" | "no-results" | "error" | "no-permission" | "incomplete";

const props = withDefaults(
  defineProps<{
    variant?: EmptyVariant;
    title?: string;
    description?: string;
    compact?: boolean;
  }>(),
  {
    variant: "no-data",
    title: "",
    description: "",
    compact: false,
  },
);

const icon = computed(() => {
  if (props.variant === "no-results") return Search;
  if (props.variant === "error") return Warning;
  if (props.variant === "no-permission") return Lock;
  if (props.variant === "incomplete") return CircleCheck;
  return Document;
});

const fallbackTitle = computed(() => {
  if (props.variant === "no-results") return "没有找到匹配结果";
  if (props.variant === "error") return "内容加载失败";
  if (props.variant === "no-permission") return "暂无权查看";
  if (props.variant === "incomplete") return "还有内容未完成";
  return "暂无数据";
});
</script>

<template>
  <div :class="['app-empty-state', `app-empty-state--${variant}`, { 'app-empty-state--compact': compact }]">
    <span class="app-empty-icon" aria-hidden="true"><el-icon><component :is="icon" /></el-icon></span>
    <div class="app-empty-copy">
      <h3>{{ title || fallbackTitle }}</h3>
      <p v-if="description">{{ description }}</p>
    </div>
    <div v-if="$slots.actions || $slots.default" class="app-empty-actions">
      <slot name="actions" />
      <slot />
    </div>
  </div>
</template>

<style scoped>
.app-empty-state {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  min-height: 120px;
  padding: 22px 0;
  text-align: left;
}

.app-empty-state--compact {
  min-height: 88px;
  padding: 16px 0;
}

.app-empty-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  margin-top: 1px;
  flex: 0 0 auto;
  color: var(--mb-text-muted);
  font-size: 16px;
}

.app-empty-state--error .app-empty-icon {
  color: var(--mb-danger);
}

.app-empty-state--no-permission .app-empty-icon {
  color: var(--mb-warning);
}

.app-empty-state--incomplete .app-empty-icon {
  color: var(--mb-primary);
}

.app-empty-copy {
  min-width: 0;
}

.app-empty-state h3 {
  margin: 0;
  color: var(--mb-text);
  font-size: 13px;
  font-weight: 600;
}

.app-empty-state p {
  max-width: 520px;
  margin: 4px 0 0;
  color: var(--mb-text-muted);
  font-size: 13px;
  line-height: 1.6;
}

.app-empty-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
  flex: 0 0 auto;
}
</style>