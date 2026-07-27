<script setup lang="ts">
import { useRouter } from "vue-router";
import { ChatDotRound, TrendCharts, Lock, ArrowDown } from "@element-plus/icons-vue";

const router = useRouter();

function goLogin() {
  router.push("/login");
}

function goRegister() {
  router.push("/register");
}

function goStart() {
  router.push("/register");
}

// ????????? - ????????? animate-active ?
const vIntersect = {
  mounted(el: HTMLElement) {
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) {
          el.classList.add("animate-active");
          observer.unobserve(el);
        }
      },
      { threshold: 0.1 }
    );
    observer.observe(el);
  },
};
</script>

<template>
  <div class="home-container">
    <!-- ===== 顶部导航栏 ===== -->
    <header class="navbar">
      <div class="navbar-inner">
        <div class="navbar-left" @click="router.push('/')">
          <div class="logo-icon">
            <svg width="36" height="36" viewBox="0 0 56 56" fill="none">
              <circle cx="28" cy="28" r="26" fill="#6C9BCF" opacity="0.15" />
              <circle cx="28" cy="28" r="18" fill="#7DCEA0" opacity="0.25" />
              <path
                d="M28 14 L28 22 M28 34 L28 42 M18 28 L24 28 M32 28 L38 28"
                stroke="#6C9BCF"
                stroke-width="2.5"
                stroke-linecap="round"
                opacity="0.6"
              />
              <circle cx="28" cy="28" r="6" fill="#6C9BCF" />
              <circle cx="28" cy="28" r="3" fill="white" />
            </svg>
          </div>
          <span class="logo-text">MindBridge <span class="logo-sub">心灵桥梁</span></span>
        </div>
        <div class="navbar-right">
          <el-button class="nav-btn nav-login" @click="goLogin">登录</el-button>
          <el-button class="nav-btn nav-register" @click="goRegister">注册</el-button>
        </div>
      </div>
    </header>

    <!-- ===== 首屏英雄区 ===== -->
    <section class="hero-section">
      <div class="hero-bg-decoration">
        <div class="deco-circle deco-1" />
        <div class="deco-circle deco-2" />
        <div class="deco-circle deco-3" />
      </div>
      <div class="hero-content">
        <h1 class="hero-title">
          <span class="title-line">每一次倾诉，</span>
          <span class="title-line gradient-text">都值得被聆听</span>
        </h1>
        <p class="hero-subtitle">
          AI 心理疏导陪伴平台 · 随时随地，安心倾诉
        </p>
        <el-button class="hero-btn" @click="goStart">开始使用</el-button>
      </div>
    </section>

    <!-- ===== 三大功能卡片区 ===== -->
    <section class="features-section">
      <h2 class="section-title">核心功能</h2>
      <p class="section-desc">全方位的心理支持，守护你的心灵健康</p>
      <div class="features-grid">
        <!-- 卡片 1: AI智能对话 -->
        <div class="feature-card scroll-animate fade-up" v-intersect style="transition-delay: 0.05s">
          <div class="card-icon-wrap" style="background: rgba(108, 155, 207, 0.12)">
            <el-icon :size="32" color="#6C9BCF"><ChatDotRound /></el-icon>
          </div>
          <h3 class="card-title">AI 智能对话</h3>
          <p class="card-desc">
            基于先进 AI 模型的心理疏导与共情倾听，24 小时在线陪伴，随时倾诉你的心事。
          </p>
        </div>
        <!-- 卡片 2: 情绪追踪 -->
        <div class="feature-card scroll-animate fade-up" v-intersect style="transition-delay: 0.2s">
          <div class="card-icon-wrap" style="background: rgba(125, 206, 160, 0.12)">
            <el-icon :size="32" color="#7DCEA0"><TrendCharts /></el-icon>
          </div>
          <h3 class="card-title">情绪追踪</h3>
          <p class="card-desc">
            每日心情打卡，可视化情绪变化趋势，帮你更好地了解自己的内心状态。
          </p>
        </div>
        <!-- 卡片 3: 安全守护 -->
        <div class="feature-card scroll-animate fade-up" v-intersect style="transition-delay: 0.35s">
          <div class="card-icon-wrap" style="background: rgba(166, 131, 218, 0.12)">
            <el-icon :size="32" color="#A683DA"><Lock /></el-icon>
          </div>
          <h3 class="card-title">安全守护</h3>
          <p class="card-desc">
            危机智能识别与专业转介机制，守护每一次倾诉的安全与隐私边界。
          </p>
        </div>
      </div>
    </section>

    <!-- ===== 暖心引导区 ===== -->
    <section class="cta-section scroll-animate fade-up" v-intersect>
      <div class="cta-content">
        <h2 class="cta-text">迈出第一步，让心灵被温柔接住</h2>
        <el-button class="cta-btn" @click="goRegister">立即体验</el-button>
      </div>
    </section>

    <!-- ===== "系统如何工作"步骤区 ===== -->
    <section class="steps-section scroll-animate fade-up" v-intersect>
      <h2 class="section-title">只需三步，开启心灵之旅</h2>
      <div class="steps-grid">
        <div class="step-card">
          <span class="step-number">01</span>
          <span class="step-icon">📝</span>
          <h3 class="step-title">注册与测评</h3>
          <p class="step-desc">注册并完成首次心理测评，建立情绪基线</p>
        </div>
        <div class="step-card">
          <span class="step-number">02</span>
          <span class="step-icon">💬</span>
          <h3 class="step-title">对话与记录</h3>
          <p class="step-desc">与AI进行心理疏导对话，或记录每日情绪</p>
        </div>
        <div class="step-card">
          <span class="step-number">03</span>
          <span class="step-icon">📊</span>
          <h3 class="step-title">洞察与成长</h3>
          <p class="step-desc">查看情绪趋势，获得个性化推荐</p>
        </div>
      </div>
    </section>

    <!-- ===== "用户感言"区 ===== -->
    <section class="testimonials-section scroll-animate fade-up" v-intersect>
      <h2 class="section-title">来自使用者的话</h2>
      <div class="testimonials-grid">
        <div class="testimonial-card scroll-animate slide-left" v-intersect>
          <div class="avatar-circle avatar-purple"></div>
          <h4 class="testimonial-name">小雨</h4>
          <p class="testimonial-text">"和它聊完，心里那块石头终于轻了一点"</p>
        </div>
        <div class="testimonial-card scroll-animate fade-in" v-intersect>
          <div class="avatar-circle avatar-green"></div>
          <h4 class="testimonial-name">阿明</h4>
          <p class="testimonial-text">"每天打卡成了习惯，回头看真的看到了自己的变化"</p>
        </div>
        <div class="testimonial-card scroll-animate slide-right" v-intersect>
          <div class="avatar-circle avatar-blue"></div>
          <h4 class="testimonial-name">小冉</h4>
          <p class="testimonial-text">"在这里说话不需要任何顾虑，谢谢这个温暖的角落"</p>
        </div>
      </div>
    </section>

    <!-- ===== "常见问题"区 ===== -->
    <section class="faq-section scroll-animate fade-up" v-intersect>
      <h2 class="section-title">你可能想知道</h2>
      <p class="faq-subtitle">关于 MindBridge，你关心的都在这里</p>
      <div class="faq-container">
        <el-collapse accordion>
          <el-collapse-item name="1">
            <template #title>
              <div class="faq-item-header">
                <el-icon class="faq-item-icon" :size="18" color="#6C9BCF"><ChatDotRound /></el-icon>
                <span class="faq-item-title">MindBridge 能替代心理咨询师吗？</span>
                <el-icon class="faq-arrow" :size="16"><ArrowDown /></el-icon>
              </div>
            </template>
            <div class="faq-item-body">
              <p class="faq-answer">
                不能。MindBridge 是情绪疏导与陪伴辅助工具，基于AI对话提供即时情绪支持，但不提供诊断或治疗。如果你正处于严重的心理困扰，请务必寻求专业医生的帮助。
              </p>
            </div>
          </el-collapse-item>
          <el-collapse-item name="2">
            <template #title>
              <div class="faq-item-header">
                <el-icon class="faq-item-icon" :size="18" color="#6C9BCF"><ChatDotRound /></el-icon>
                <span class="faq-item-title">我的聊天记录安全吗？</span>
                <el-icon class="faq-arrow" :size="16"><ArrowDown /></el-icon>
              </div>
            </template>
            <div class="faq-item-body">
              <p class="faq-answer">
                安全。所有对话内容采用 AES 加密存储，你的个人信息严格脱敏。系统还支持匿名模式，疏导师只能看到你的匿名编号。
              </p>
            </div>
          </el-collapse-item>
          <el-collapse-item name="3">
            <template #title>
              <div class="faq-item-header">
                <el-icon class="faq-item-icon" :size="18" color="#6C9BCF"><ChatDotRound /></el-icon>
                <span class="faq-item-title">情绪打卡有什么作用？</span>
                <el-icon class="faq-arrow" :size="16"><ArrowDown /></el-icon>
              </div>
            </template>
            <div class="faq-item-body">
              <p class="faq-answer">
                情绪打卡能帮你看见情绪的变化轨迹。通过持续记录心情、标签和日记，系统会生成你的专属情绪趋势图，让你更了解自己，也方便在需要时回顾成长。
              </p>
            </div>
          </el-collapse-item>
        </el-collapse>
      </div>
    </section>

    <!-- ===== 页脚 ===== -->
    <footer class="footer scroll-animate fade-in" v-intersect>
      <p class="footer-text">&copy; 2026 MindBridge 心灵桥梁</p>
    </footer>
  </div>
</template>

<style scoped>
/* ===== 全局 ===== */
.home-container {
  min-height: 100vh;
  background: linear-gradient(180deg, #f0f4ff 0%, #f5f0ff 40%, #e8f8ee 100%);
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto,
    "Helvetica Neue", Arial, "Noto Sans SC", sans-serif;
  overflow-x: hidden;
}

/* ===== 导航栏 ===== */
.navbar {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  z-index: 100;
  background: rgba(255, 255, 255, 0.85);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  border-bottom: 1px solid rgba(108, 155, 207, 0.08);
}

.navbar-inner {
  max-width: 1100px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  height: 64px;
}

.navbar-left {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
}

.logo-icon {
  display: flex;
  align-items: center;
}

.logo-text {
  font-size: 20px;
  font-weight: 700;
  color: #4a7fb5;
  letter-spacing: 1px;
}

.logo-sub {
  font-weight: 400;
  color: #8ab4d4;
  font-size: 14px;
  margin-left: 4px;
}

.navbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.nav-btn {
  border-radius: 24px;
  padding: 8px 24px;
  font-size: 14px;
  font-weight: 500;
  border: none;
  transition: all 0.25s ease;
}

.nav-login {
  color: #6c9bcf;
  background: rgba(108, 155, 207, 0.08);
}

.nav-login:hover {
  background: rgba(108, 155, 207, 0.18);
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(108, 155, 207, 0.2);
}

.nav-register {
  color: #fff;
  background: linear-gradient(135deg, #6c9bcf 0%, #7dcea0 100%);
}

.nav-register:hover {
  transform: translateY(-1px);
  box-shadow: 0 4px 14px rgba(108, 155, 207, 0.3);
  opacity: 0.92;
}

/* ===== 首屏英雄区 ===== */
.hero-section {
  position: relative;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 100px 24px 80px;
  overflow: hidden;
}

.hero-bg-decoration {
  position: absolute;
  inset: 0;
  pointer-events: none;
}

.deco-circle {
  position: absolute;
  border-radius: 50%;
}

.deco-1 {
  width: 400px;
  height: 400px;
  background: radial-gradient(
    circle,
    rgba(108, 155, 207, 0.10) 0%,
    transparent 70%
  );
  top: -120px;
  right: -80px;
}

.deco-2 {
  width: 320px;
  height: 320px;
  background: radial-gradient(
    circle,
    rgba(125, 206, 160, 0.08) 0%,
    transparent 70%
  );
  bottom: -60px;
  left: -60px;
}

.deco-3 {
  width: 200px;
  height: 200px;
  background: radial-gradient(
    circle,
    rgba(166, 131, 218, 0.08) 0%,
    transparent 70%
  );
  top: 40%;
  left: 10%;
}

.hero-content {
  position: relative;
  z-index: 1;
  text-align: center;
  max-width: 700px;
}

.hero-title {
  font-size: 52px;
  font-weight: 800;
  line-height: 1.25;
  margin: 0 0 20px;
  letter-spacing: 2px;
}

.title-line {
  display: block;
  color: #2c3e50;
}

.gradient-text {
  background: linear-gradient(135deg, #6c9bcf 0%, #7dcea0 100%);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
}

.hero-subtitle {
  font-size: 20px;
  color: #7a8a9a;
  line-height: 1.7;
  margin: 0 0 44px;
  letter-spacing: 1px;
}

.hero-btn {
  border-radius: 24px;
  padding: 14px 48px;
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 3px;
  color: #fff;
  background: linear-gradient(135deg, #6c9bcf 0%, #7dcea0 100%);
  border: none;
  transition: all 0.3s ease;
}

.hero-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 24px rgba(108, 155, 207, 0.35);
  opacity: 0.92;
}

/* ===== 功能卡片区 ===== */
.features-section {
  max-width: 1100px;
  margin: 0 auto;
  padding: 80px 24px 100px;
  text-align: center;
}

.section-title {
  font-size: 36px;
  font-weight: 700;
  color: #2c3e50;
  margin: 0 0 12px;
  letter-spacing: 2px;
}

.section-desc {
  font-size: 18px;
  color: #7a8a9a;
  margin: 0 0 56px;
  letter-spacing: 1px;
}

.features-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 28px;
}

.feature-card {
  background: rgba(255, 255, 255, 0.85);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
  border-radius: 16px;
  padding: 36px 28px 32px;
  text-align: center;
  box-shadow: 0 4px 16px rgba(108, 155, 207, 0.08);
  transition: all 0.3s ease;
  cursor: default;
}

.feature-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 12px 32px rgba(108, 155, 207, 0.15);
}

.card-icon-wrap {
  width: 68px;
  height: 68px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 16px;
  margin: 0 auto 20px;
}

.card-title {
  font-size: 22px;
  font-weight: 700;
  color: #2c3e50;
  margin: 0 0 12px;
  letter-spacing: 1px;
}

.card-desc {
  font-size: 15px;
  color: #7a8a9a;
  line-height: 1.7;
  margin: 0;
}

/* ===== 暖心引导区 ===== */
.cta-section {
  max-width: 800px;
  margin: 0 auto;
  padding: 0 24px 80px;
}

.cta-content {
  background: linear-gradient(
    135deg,
    rgba(108, 155, 207, 0.06) 0%,
    rgba(125, 206, 160, 0.06) 100%
  );
  border-radius: 16px;
  padding: 60px 40px;
  text-align: center;
  box-shadow: 0 4px 16px rgba(108, 155, 207, 0.06);
  transition: all 0.3s ease;
}

.cta-content:hover {
  box-shadow: 0 8px 28px rgba(108, 155, 207, 0.12);
}

.cta-text {
  font-size: 30px;
  font-weight: 700;
  color: #2c3e50;
  margin: 0 0 32px;
  letter-spacing: 2px;
}

.cta-btn {
  border-radius: 24px;
  padding: 14px 52px;
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 3px;
  color: #fff;
  background: linear-gradient(135deg, #6c9bcf 0%, #7dcea0 100%);
  border: none;
  transition: all 0.3s ease;
}

.cta-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 24px rgba(108, 155, 207, 0.35);
  opacity: 0.92;
}

/* ===== 页脚 ===== */
.footer {
  text-align: center;
  padding: 28px 24px;
  border-top: 1px solid rgba(108, 155, 207, 0.08);
}

.footer-text {
  font-size: 14px;
  color: #a0b0c0;
  margin: 0;
  letter-spacing: 1px;
}

/* ===== 响应式 ===== */
@media (max-width: 820px) {
  .features-grid {
    grid-template-columns: 1fr;
    gap: 20px;
  }

  .hero-title {
    font-size: 36px;
  }

  .section-title {
    font-size: 28px;
  }

  .cta-text {
    font-size: 24px;
  }

  .hero-subtitle {
    font-size: 17px;
  }

  .cta-content {
    padding: 40px 24px;
  }

  .features-section {
    padding: 60px 20px 80px;
  }
}

/* ===== 常见问题区 - 移动端 ===== */
@media (max-width: 820px) {
  .faq-section {
    padding: 0 20px 80px;
  }

  .faq-title {
    font-size: 28px;
  }

  .faq-container :deep(.el-collapse-item) {
    margin-bottom: 12px;
  }

  .faq-container :deep(.el-collapse-item__header) {
    padding: 10px 16px;
    min-height: 44px;
  }

  .faq-container :deep(.el-collapse-item__content) {
    padding: 12px 16px;
  }

  .faq-item-title {
    font-size: 14px;
  }
}

@media (max-width: 480px) {
  .faq-title {
    font-size: 24px;
  }

  .faq-item-title {
    font-size: 13px;
  }
}

@media (max-width: 480px) {
  .hero-title {
    font-size: 28px;
  }

  .logo-sub {
    display: none;
  }

  .navbar-inner {
    padding: 0 16px;
  }

  .hero-section {
    padding: 80px 16px 60px;
  }

  .hero-btn {
    padding: 12px 36px;
    font-size: 16px;
  }
}

/* ===== 滚动动画 ===== */
.scroll-animate {
  opacity: 0;
  transition: opacity 0.8s cubic-bezier(0.23, 1, 0.32, 1), transform 0.8s cubic-bezier(0.23, 1, 0.32, 1);
}

.scroll-animate.animate-active {
  opacity: 1;
  transform: translateX(0) translateY(0);
}

.fade-up {
  transform: translateY(60px);
}

.fade-in {
  transform: translateY(0);
}

.slide-left {
  transform: translateX(-60px);
}

.slide-right {
  transform: translateX(60px);
}

/* ===== 英雄区加载微动画 ===== */
.hero-section .hero-content {
  opacity: 0;
  transform: translateY(20px);
  animation: heroFadeUp 0.8s ease-out 0.3s forwards;
}

@keyframes heroFadeUp {
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* ===== 步骤区 ===== */
.steps-section {
  max-width: 1100px;
  margin: 0 auto;
  padding: 80px 24px 100px;
  text-align: center;
}

.steps-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 28px;
  margin-top: 56px;
}

.step-card {
  background: rgba(255, 255, 255, 0.85);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
  border-radius: 16px;
  padding: 40px 28px 36px;
  text-align: center;
  box-shadow: 0 4px 16px rgba(108, 155, 207, 0.08);
  transition: all 0.3s ease;
  cursor: default;
  position: relative;
  overflow: hidden;
}

.step-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 12px 32px rgba(108, 155, 207, 0.15);
}

.step-number {
  position: absolute;
  top: 12px;
  right: 20px;
  font-size: 56px;
  font-weight: 800;
  color: rgba(108, 155, 207, 0.12);
  line-height: 1;
  pointer-events: none;
}

.step-icon {
  font-size: 40px;
  display: block;
  margin-bottom: 16px;
}

.step-title {
  font-size: 20px;
  font-weight: 700;
  color: #2c3e50;
  margin: 0 0 10px;
  letter-spacing: 1px;
}

.step-desc {
  font-size: 15px;
  color: #7a8a9a;
  line-height: 1.7;
  margin: 0;
}

/* ===== 用户感言区 ===== */
.testimonials-section {
  max-width: 1100px;
  margin: 0 auto;
  padding: 0 24px 100px;
  text-align: center;
}

.testimonials-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 28px;
  margin-top: 56px;
}

.testimonial-card {
  background: rgba(255, 255, 255, 0.85);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
  border-radius: 12px;
  padding: 36px 24px 32px;
  text-align: center;
  box-shadow: 0 4px 16px rgba(108, 155, 207, 0.08);
  transition: all 0.3s ease;
  cursor: default;
}

.testimonial-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 8px 28px rgba(108, 155, 207, 0.15);
}

.avatar-circle {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  margin: 0 auto 16px;
}

.avatar-purple {
  background: linear-gradient(135deg, #A683DA, #C9A8E8);
}

.avatar-green {
  background: linear-gradient(135deg, #7DCEA0, #A8E6C1);
}

.avatar-blue {
  background: linear-gradient(135deg, #6C9BCF, #A8C8E8);
}

.testimonial-name {
  font-size: 18px;
  font-weight: 700;
  color: #2c3e50;
  margin: 0 0 8px;
  letter-spacing: 1px;
}

.testimonial-text {
  font-size: 14px;
  color: #7a8a9a;
  line-height: 1.7;
  margin: 0;
  font-style: italic;
}

/* ===== 常见问题区 ===== */
.faq-section {
  max-width: 800px;
  margin: 0 auto;
  padding: 0 24px 100px;
  text-align: center;
}

.faq-section .section-title {
  margin-bottom: 4px;
}

.faq-subtitle {
  font-size: 15px;
  color: #A0B0C0;
  margin: 0 0 44px;
  letter-spacing: 1px;
}

.faq-container {
  text-align: left;
}

/* el-collapse 卡片样式覆盖 */
.faq-container :deep(.el-collapse) {
  border: none;
}

.faq-container :deep(.el-collapse-item) {
  display: block;
  background: #ffffff;
  border: 1px solid #E8ECF1;
  border-radius: 12px;
  margin-bottom: 16px;
  box-shadow: 0 2px 8px rgba(108, 155, 207, 0.06);
  transition: all 0.3s ease;
  overflow: hidden;
}

.faq-container :deep(.el-collapse-item:hover) {
  border-color: #C5D9F0;
  transform: translateY(-2px);
  box-shadow: 0 6px 20px rgba(108, 155, 207, 0.12);
}

.faq-container :deep(.el-collapse-item__header) {
  display: flex;
  align-items: center;
  height: auto;
  min-height: 52px;
  padding: 12px 20px;
  line-height: 1.5;
  border: none;
  cursor: pointer;
  background: #ffffff;
  transition: background 0.3s ease;
}

.faq-container :deep(.el-collapse-item__header:hover) {
  background: #F5F9FF;
}

.faq-item-header {
  display: flex;
  align-items: center;
  width: 100%;
  gap: 10px;
}

.faq-item-icon {
  flex-shrink: 0;
  display: flex;
  align-items: center;
}

.faq-item-title {
  flex: 1;
  font-size: 15px;
  font-weight: 500;
  color: #303133;
  text-align: left;
}

.faq-arrow {
  flex-shrink: 0;
  transition: transform 0.3s ease;
  color: #A0B0C0;
}

.faq-container :deep(.el-collapse-item.is-active) .faq-arrow {
  transform: rotate(180deg);
}

.faq-container :deep(.el-collapse-item__wrap) {
  border: none;
  background: #FAFBFC;
}

.faq-container :deep(.el-collapse-item__content) {
  padding: 16px 20px;
  font-size: 14px;
  color: #606266;
  line-height: 1.8;
  background: #FAFBFC;
  border-top: 1px solid #F0F2F5;
}

.faq-answer {
  margin: 0;
  font-size: 14px;
  color: #606266;
  line-height: 1.8;
}


/* ===== 响应式 - 新区块 ===== */
@media (max-width: 820px) {
  .steps-grid {
    grid-template-columns: 1fr;
    gap: 20px;
  }

  .testimonials-grid {
    grid-template-columns: 1fr;
    gap: 20px;
  }

  .steps-section {
    padding: 60px 20px 80px;
  }

  .testimonials-section {
    padding: 0 20px 80px;
  }

  .faq-section {
    padding: 0 20px 80px;
  }

  .step-number {
    font-size: 44px;
  }
}

@media (max-width: 480px) {
  .step-icon {
    font-size: 32px;
  }

  .step-title {
    font-size: 18px;
  }
}
</style>
