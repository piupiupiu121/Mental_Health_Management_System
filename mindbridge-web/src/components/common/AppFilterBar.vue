<script setup lang="ts">
import AppToolbar from "./AppToolbar.vue";
</script>

<template>
  <AppToolbar>
    <template #filters><slot /></template>
  </AppToolbar>
</template>