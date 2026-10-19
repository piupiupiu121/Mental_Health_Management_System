<script setup lang="ts">
withDefaults(
  defineProps<{
    title?: string;
    description?: string;
    count?: number | string;
    mobileHint?: string;
  }>(),
  {
    title: "",
    description: "",
    count: "",
    mobileHint: "",
  },
);
</script>

<template>
  <section class="app-table-shell">
    <header v-if="title || description || count !== '' || $slots.actions" class="app-table-head">
      <div class="app-table-copy">
        <div class="app-table-title-row">
          <h2 v-if="title">{{ title }}</h2>
          <span v-if="count !== ''" class="app-table-count">{{ count }}</span>
        </div>
        <p v-if="description">{{ description }}</p>
      </div>
      <div v-if="$slots.actions" class="app-table-actions"><slot name="actions" /></div>
    </header>
    <div v-if="mobileHint" class="app-table-mobile-hint">{{ mobileHint }}</div>
    <div class="app-table-body"><slot /></div>
    <footer v-if="$slots.footer" class="app-table-footer"><slot name="footer" /></footer>
  </section>
</template>

<style scoped>
.app-table-shell {
  min-width: 0;
  margin-top: 8px;
  border-top: 1px solid var(--mb-border-strong);
  border-bottom: 1px solid var(--mb-border);
}

.app-table-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 0;
}

.app-table-copy {
  min-width: 0;
}

.app-table-title-row {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.app-table-title-row h2 {
  margin: 0;
  color: var(--mb-text);
  font-size: 14px;
  font-weight: 600;
}

.app-table-count {
  color: var(--mb-text-muted);
  font-family: "Consolas", monospace;
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}

.app-table-copy p {
  margin: 4px 0 0;
  color: var(--mb-text-muted);
  font-size: 13px;
  line-height: 1.5;
}

.app-table-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.app-table-body {
  min-width: 0;
}

.app-table-footer {
  display: flex;
  justify-content: flex-end;
  padding: 10px 0;
  border-top: 1px solid var(--mb-border);
}

.app-table-mobile-hint {
  display: none;
  padding: 8px 0;
  color: var(--mb-text-muted);
  font-size: 13px;
}

@media (max-width: 768px) {
  .app-table-head {
    flex-direction: column;
  }

  .app-table-actions {
    width: 100%;
  }

  .app-table-mobile-hint {
    display: block;
  }

  .app-table-body {
    overflow-x: auto;
  }
}
</style>