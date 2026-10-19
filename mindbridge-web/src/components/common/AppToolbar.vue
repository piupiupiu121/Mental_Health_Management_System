<script setup lang="ts">
withDefaults(
  defineProps<{
    title?: string;
    description?: string;
    count?: number | string;
  }>(),
  {
    title: "",
    description: "",
    count: "",
  },
);
</script>

<template>
  <section class="app-toolbar">
    <header v-if="title || description || $slots.actions" class="app-toolbar-head">
      <div class="app-toolbar-copy">
        <div v-if="title" class="app-toolbar-title-row">
          <h2 v-if="title">{{ title }}</h2>
          <span v-if="count !== ''" class="app-toolbar-count">{{ count }}</span>
        </div>
        <p v-if="description">{{ description }}</p>
      </div>
      <div v-if="$slots.actions" class="app-toolbar-actions"><slot name="actions" /></div>
    </header>
    <div v-if="$slots.filters" class="app-toolbar-filters"><slot name="filters" /></div>
    <div v-if="$slots.bulk" class="app-toolbar-bulk"><slot name="bulk" /></div>
  </section>
</template>

<style scoped>
.app-toolbar {
  border-top: 1px solid var(--mb-border-strong);
  border-bottom: 1px solid var(--mb-border);
}

.app-toolbar-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 0;
}

.app-toolbar-title-row {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.app-toolbar-title-row h2 {
  margin: 0;
  color: var(--mb-text);
  font-size: 14px;
  font-weight: 600;
}

.app-toolbar-count {
  color: var(--mb-text-muted);
  font-family: "Consolas", monospace;
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}

.app-toolbar-copy p {
  margin: 4px 0 0;
  color: var(--mb-text-muted);
  font-size: 13px;
  line-height: 1.5;
}

.app-toolbar-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.app-toolbar-filters {
  padding: 10px 0 12px;
  border-top: 1px solid var(--mb-border);
}

.app-toolbar-bulk {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 0;
  border-top: 1px solid var(--mb-border);
  color: var(--mb-primary-dark);
}

@media (max-width: 768px) {
  .app-toolbar-head {
    flex-direction: column;
  }

  .app-toolbar-actions {
    width: 100%;
  }
}
</style>