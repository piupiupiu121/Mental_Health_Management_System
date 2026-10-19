<script setup lang="ts">
import { useUserStore } from "@/stores/user";

const userStore = useUserStore();
</script>

<template>
  <div class="user-home">
    <div class="welcome-card">
      <h1 class="welcome-title">
        欢迎回来，<span class="welcome-name">{{ userStore.username || "用户" }}</span>
      </h1>
      <p class="welcome-desc">今天感觉怎么样？让 MindBridge 陪伴你的每一次倾诉。</p>
    </div>
  </div>
</template>

<style scoped>
.user-home {
  max-width: 800px;
  margin: 0 auto;
}

.welcome-card {
  background: var(--mb-surface-muted);
  border-radius: 16px;
  padding: 48px 40px;
  text-align: center;
}

.welcome-title {
  font-size: 28px;
  font-weight: 700;
  color: #1f2d2a;
  margin: 0 0 12px;
}

.welcome-name {
  background: var(--mb-primary);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
}

.welcome-desc {
  font-size: 16px;
  color: #7a8a9a;
  margin: 0;
}

/* Final visual pass */
.user-home { max-width: 980px; }
.welcome-card { padding: 38px 34px; border: 1px solid var(--mb-border); border-radius: var(--mb-radius-lg); background: var(--mb-card); text-align: left; }
.welcome-title { color: var(--mb-text); font-size: 26px; font-weight: 650; letter-spacing: -0.4px; }
.welcome-name { color: var(--mb-primary); -webkit-text-fill-color: currentColor; }
.welcome-desc { color: var(--mb-text-muted); font-size: 14px; }
</style>