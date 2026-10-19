<script setup lang="ts">
import { computed } from "vue";

type ButtonVariant = "primary" | "secondary" | "ghost" | "danger" | "text";
type ButtonSize = "sm" | "md" | "lg";

defineOptions({ inheritAttrs: false });

const props = withDefaults(
  defineProps<{
    variant?: ButtonVariant;
    size?: ButtonSize;
    htmlType?: "button" | "submit" | "reset";
    block?: boolean;
    iconOnly?: boolean;
    loading?: boolean;
    disabled?: boolean;
  }>(),
  {
    variant: "secondary",
    size: "md",
    htmlType: "button",
    block: false,
    iconOnly: false,
    loading: false,
    disabled: false,
  },
);

const classes = computed(() => [
  "app-button",
  `app-button--${props.variant}`,
  `app-button--${props.size}`,
  {
    "app-button--block": props.block,
    "app-button--icon-only": props.iconOnly,
    "is-loading": props.loading,
  },
]);
</script>

<template>
  <button
    v-bind="$attrs"
    :type="htmlType"
    :class="classes"
    :disabled="disabled || loading"
    :aria-busy="loading || undefined"
  >
    <span v-if="loading" class="app-button-spinner" aria-hidden="true" />
    <slot v-else-if="iconOnly" />
    <slot v-else name="prefix" />
    <span v-if="!iconOnly" class="app-button-label"><slot /></span>
    <slot v-if="!iconOnly" name="suffix" />
  </button>
</template>

<style scoped>
.app-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  flex: 0 0 auto;
  border: 1px solid transparent;
  border-radius: 3px;
  font-family: inherit;
  font-weight: 550;
  line-height: 1;
  white-space: nowrap;
  cursor: pointer;
  transition:
    color 0.14s ease,
    background-color 0.14s ease,
    border-color 0.14s ease,
    opacity 0.14s ease,
    transform 0.14s ease;
}

.app-button:focus-visible {
  outline: 2px solid rgba(36, 91, 82, 0.42);
  outline-offset: 2px;
}

.app-button--sm {
  height: 30px;
  padding: 0 10px;
  font-size: 13px;
}

.app-button--md {
  height: 34px;
  padding: 0 12px;
  font-size: 13px;
}

.app-button--lg {
  height: 40px;
  padding: 0 16px;
  font-size: 13px;
}

.app-button--icon-only {
  width: 34px;
  padding: 0;
}

.app-button--icon-only.app-button--sm {
  width: 30px;
}

.app-button--icon-only.app-button--lg {
  width: 40px;
}

.app-button--block {
  width: 100%;
}

.app-button--primary {
  color: #fbfaf6;
  background: var(--mb-primary);
  border-color: var(--mb-primary);
}

.app-button--primary:hover:not(:disabled) {
  background: var(--mb-primary-dark);
  border-color: var(--mb-primary-dark);
}

.app-button--secondary {
  color: var(--mb-text-secondary);
  background: transparent;
  border-color: var(--mb-border-strong);
}

.app-button--secondary:hover:not(:disabled) {
  color: var(--mb-text);
  background: var(--mb-surface-muted);
  border-color: var(--mb-text-muted);
}

.app-button--ghost {
  color: var(--mb-text-secondary);
  background: transparent;
  border-color: transparent;
}

.app-button--ghost:hover:not(:disabled) {
  color: var(--mb-text);
  background: var(--mb-surface-muted);
}

.app-button--danger {
  color: #fff;
  background: var(--mb-danger);
  border-color: var(--mb-danger);
}

.app-button--danger:hover:not(:disabled) {
  background: #87362f;
  border-color: #87362f;
}

.app-button--text {
  height: auto;
  min-height: 24px;
  padding: 0;
  color: var(--mb-primary);
  background: transparent;
  border: 0;
  border-bottom: 1px solid transparent;
}

.app-button--text:hover:not(:disabled) {
  color: var(--mb-primary-dark);
  border-bottom-color: currentColor;
}

@media (hover: hover) {
  .app-button:not(:disabled):hover {
    transform: translateY(-1px);
  }
}

.app-button:not(:disabled):active {
  transform: translateY(1px) scale(0.99);
}
.app-button:disabled {
  cursor: not-allowed;
  opacity: 0.42;
}

.app-button-spinner {
  width: 12px;
  height: 12px;
  border: 1.5px solid currentColor;
  border-top-color: transparent;
  border-radius: 50%;
  animation: app-button-spin 0.7s linear infinite;
}

@keyframes app-button-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>