<script setup lang="ts">
defineProps<{ title: string; subtitle?: string }>();
</script>

<template>
  <header class="app-page-header">
    <div>
      <h2 class="app-page-title">{{ title }}</h2>
      <p v-if="subtitle" class="app-page-subtitle">{{ subtitle }}</p>
    </div>
    <div class="app-page-actions"><slot name="actions" /></div>
  </header>
</template>