<script setup lang="ts">
import AppTableShell from "./AppTableShell.vue";

withDefaults(
  defineProps<{
    title?: string;
    description?: string;
    count?: number | string;
    hint?: string;
  }>(),
  {
    title: "",
    description: "",
    count: "",
    hint: "",
  },
);
</script>

<template>
  <AppTableShell :title="title" :description="description" :count="count" :mobile-hint="hint">
    <template v-if="$slots.actions" #actions><slot name="actions" /></template>
    <slot />
    <template v-if="$slots.footer" #footer><slot name="footer" /></template>
  </AppTableShell>
</template>