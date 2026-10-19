<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from "vue";
import { useRouter } from "vue-router";
import {
  ArrowDown,
  ArrowRight,
  ChatDotRound,
  CircleCheck,
  Lock,
  TrendCharts,
  WarningFilled,
} from "@element-plus/icons-vue";
import AppBrand from "@/components/common/AppBrand.vue";

const router = useRouter();

function goLogin() {
  router.push("/login");
}

function goRegister() {
  router.push("/register");
}
const heroCopyOffset = ref(0);
const heroVisualOffset = ref(0);
const backdropOffset = ref(0);
const prefersReducedMotion = ref(false);
let scrollFrame = 0;
let motionQuery: MediaQueryList | null = null;

const heroCopyStyle = computed(() => ({
  transform: prefersReducedMotion.value ? undefined : `translate3d(0, ${heroCopyOffset.value}px, 0)`,
}));

const heroVisualStyle = computed(() => ({
  "--parallax-y": `${prefersReducedMotion.value ? 0 : heroVisualOffset.value}px`,
}) as Record<string, string>);

const backdropStyle = computed(() => ({
  transform: prefersReducedMotion.value ? undefined : `translate3d(0, ${backdropOffset.value}px, 0)`,
}));

function updateParallax() {
  if (prefersReducedMotion.value) {
    heroCopyOffset.value = 0;
    heroVisualOffset.value = 0;
    backdropOffset.value = 0;
    return;
  }
  const progress = Math.max(0, window.scrollY);
  const mobileFactor = window.innerWidth <= 768 ? 0.55 : 1;
  heroCopyOffset.value = Math.min(progress * 0.05 * mobileFactor, 30);
  heroVisualOffset.value = Math.min(progress * 0.14 * mobileFactor, 80);
  backdropOffset.value = Math.min(progress * 0.08 * mobileFactor, 48);
}

function handleParallaxScroll() {
  if (scrollFrame) return;
  scrollFrame = window.requestAnimationFrame(() => {
    scrollFrame = 0;
    updateParallax();
  });
}

function handleMotionPreference(event: MediaQueryListEvent) {
  prefersReducedMotion.value = event.matches;
  updateParallax();
}

onMounted(() => {
  motionQuery = window.matchMedia("(prefers-reduced-motion: reduce)");
  prefersReducedMotion.value = motionQuery.matches;
  updateParallax();
  window.addEventListener("scroll", handleParallaxScroll, { passive: true });
  motionQuery.addEventListener("change", handleMotionPreference);
});

onUnmounted(() => {
  window.removeEventListener("scroll", handleParallaxScroll);
  motionQuery?.removeEventListener("change", handleMotionPreference);
  if (scrollFrame) window.cancelAnimationFrame(scrollFrame);
});

const revealObservers = new WeakMap<HTMLElement, IntersectionObserver>();

const vReveal = {
  mounted(el: HTMLElement, binding: { value?: { delay?: number } }) {
    el.classList.add("reveal");
    el.style.setProperty("--reveal-delay", `${binding.value?.delay ?? 0}ms`);

    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      el.classList.add("is-revealed");
      return;
    }

    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) {
          el.classList.add("is-revealed");
        } else {
          el.classList.remove("is-revealed");
        }
      },
      {
        threshold: 0.16,
        rootMargin: "-6% 0px -10% 0px",
      },
    );

    revealObservers.set(el, observer);
    observer.observe(el);
  },
  unmounted(el: HTMLElement) {
    revealObservers.get(el)?.disconnect();
    revealObservers.delete(el);
  },
};
</script>

<template>
  <div class="home-page">
    <header class="site-header">
      <div class="header-inner">
        <button class="brand-button" aria-label="返回首页" @click="router.push('/home')">
          <AppBrand subtitle="心灵桥梁" />
        </button>

        <nav class="site-nav" aria-label="主导航">
          <a href="#features">核心功能</a>
          <a href="#how-it-works">使用方式</a>
          <a href="#faq">常见问题</a>
        </nav>

        <div class="header-actions">
          <el-button text @click="goLogin">登录</el-button>
          <el-button type="primary" @click="goRegister">开始使用</el-button>
        </div>
      </div>
    </header>

    <main>
      <section class="hero">
        <div class="hero-backdrop" aria-hidden="true" :style="backdropStyle">
          <svg viewBox="0 0 1400 820" preserveAspectRatio="none">
            <path class="bridge-line bridge-line-main" d="M-80 650 C170 420 300 250 520 300 S820 620 1080 430 S1330 250 1480 330" />
            <path class="bridge-line bridge-line-soft" d="M-60 720 C210 540 380 380 610 430 S930 720 1190 520 S1390 390 1490 450" />
            <path class="bridge-line bridge-line-grid" d="M210 0V820M470 0V820M730 0V820M990 0V820M1250 0V820" />
          </svg>
        </div>

        <div class="hero-copy" :style="heroCopyStyle">
          <p class="eyebrow"><span />心理支持，从一个安全的空间开始</p>
          <h1>不必等到<br /><em>撑不住</em>，才需要被听见。</h1>
          <p class="hero-lede">
            MindBridge 把情绪记录、心理测评与专业支持放在同一个安静、私密的空间里。
            你可以慢一点说，也可以先从一次记录开始。
          </p>

          <div class="hero-actions">
            <el-button type="primary" size="large" @click="goRegister">
              开始使用
              <el-icon class="button-arrow"><ArrowRight /></el-icon>
            </el-button>
            <a class="text-link" href="#how-it-works">
              了解如何使用
              <el-icon><ArrowRight /></el-icon>
            </a>
          </div>

          <ul class="trust-list" aria-label="产品特点">
            <li><el-icon><CircleCheck /></el-icon>隐私优先</li>
            <li><el-icon><CircleCheck /></el-icon>专业心理量表</li>
            <li><el-icon><CircleCheck /></el-icon>危机时连接专业帮助</li>
          </ul>
        </div>

        <div class="hero-visual" aria-label="MindBridge 产品界面预览" :style="heroVisualStyle">
          <div class="preview-shell">
            <div class="preview-topbar">
              <div class="window-dots" aria-hidden="true"><span /><span /><span /></div>
              <span class="preview-label">今天的记录</span>
              <span class="private-label"><el-icon><Lock /></el-icon>私密空间</span>
            </div>

            <div class="preview-content">
              <div class="preview-heading">
                <div>
                  <span class="preview-date">10 月 18 日 · 周六</span>
                  <strong>今天的心情</strong>
                </div>
                <span class="mood-score">平静</span>
              </div>

              <div class="conversation-preview">
                <div class="preview-avatar">M</div>
                <div class="assistant-bubble">
                  欢迎回来。今天有什么想慢慢说的吗？这里没有标准答案。
                </div>
              </div>
              <div class="user-bubble">最近事情有点多，脑子一直停不下来。</div>

              <div class="mood-tags">
                <span>疲惫</span>
                <span>焦虑</span>
                <span>需要休息</span>
              </div>

              <div class="trend-preview">
                <div class="trend-heading">
                  <span>最近 7 天情绪趋势</span>
                  <small>稳定中</small>
                </div>
                <svg viewBox="0 0 420 110" preserveAspectRatio="none" aria-hidden="true">
                  <path class="trend-grid" d="M0 26H420M0 56H420M0 86H420" />
                  <path
                    class="trend-line"
                    d="M0 74 C34 76 48 54 76 60 S122 72 150 48 S196 42 224 54 S270 82 300 62 S350 34 382 42 S406 36 420 30"
                  />
                </svg>
              </div>
            </div>
          </div>

          <div class="privacy-note">
            <span class="privacy-note-icon"><el-icon><Lock /></el-icon></span>
            <span><strong>你的记录只属于你</strong><small>对话与情绪数据默认私密保存</small></span>
          </div>
        </div>
      </section>

      <section v-reveal class="trust-strip" aria-label="服务原则">
        <div>
          <strong>隐私优先</strong>
          <span>减少不必要的个人信息暴露，支持匿名表达。</span>
        </div>
        <div>
          <strong>边界清晰</strong>
          <span>AI 提供陪伴与情绪支持，不替代医疗诊断。</span>
        </div>
        <div>
          <strong>及时转介</strong>
          <span>发现高风险信号时，引导连接专业援助。</span>
        </div>
      </section>

      <section id="features" class="section features-section">
        <div v-reveal class="section-intro">
          <p class="section-kicker">核心功能</p>
          <h2>需要的时候，总有一个入口</h2>
          <p>不用一次完成所有事情。对话、记录、测评，都可以从当下最需要的一步开始。</p>
        </div>

        <div class="feature-grid">
          <article v-reveal="{ delay: 40 }" class="feature-card feature-card-primary">
            <span class="feature-icon"><el-icon><ChatDotRound /></el-icon></span>
            <div>
              <h3>随时可以开始的对话</h3>
              <p>在私密空间里整理情绪、梳理困扰。AI 会先倾听，再陪你找到下一小步。</p>
            </div>
            <div class="feature-chat-card" aria-hidden="true">
              <span>你</span>
              <p>我好像一直在担心还没发生的事。</p>
              <div class="feature-chat-reply">
                <span>MindBridge</span>
                <p>听起来，你的大脑正在努力保护你。我们可以先从最具体的那件事说起。</p>
              </div>
            </div>
          </article>

          <article v-reveal="{ delay: 130 }" class="feature-card">
            <span class="feature-icon"><el-icon><TrendCharts /></el-icon></span>
            <h3>看见情绪的轨迹</h3>
            <p>用简单记录积累真实数据，回看变化，而不是只凭某一天判断自己。</p>
            <div class="mini-chart" aria-hidden="true">
              <span style="height: 36%" />
              <span style="height: 58%" />
              <span style="height: 44%" />
              <span style="height: 70%" />
              <span style="height: 54%" />
              <span style="height: 78%" />
              <span style="height: 64%" />
            </div>
          </article>

          <article v-reveal="{ delay: 220 }" class="feature-card">
            <span class="feature-icon"><el-icon><Lock /></el-icon></span>
            <h3>清楚知道安全边界</h3>
            <p>了解 AI 能做什么、不能做什么，以及什么时候应该寻求线下专业帮助。</p>
            <div class="boundary-chip"><el-icon><WarningFilled /></el-icon>危机时优先连接真人支持</div>
          </article>
        </div>
      </section>

      <section id="how-it-works" class="section how-section">
        <div v-reveal class="section-intro section-intro-compact">
          <p class="section-kicker">使用方式</p>
          <h2>从一个很小的动作开始</h2>
        </div>
        <div class="step-grid">
          <article v-reveal="{ delay: 40 }" class="step-item">
            <span class="step-number">01</span>
            <h3>记录此刻</h3>
            <p>选择情绪、写下几句话，或者只完成一次简短打卡。</p>
          </article>
          <article v-reveal="{ delay: 130 }" class="step-item">
            <span class="step-number">02</span>
            <h3>整理感受</h3>
            <p>通过对话、量表或趋势回顾，更清楚地理解正在发生什么。</p>
          </article>
          <article v-reveal="{ delay: 220 }" class="step-item">
            <span class="step-number">03</span>
            <h3>决定下一步</h3>
            <p>继续自我照顾，或在需要时连接疏导师与专业援助。</p>
          </article>
        </div>
      </section>

      <section class="boundary-section">
        <div v-reveal class="boundary-copy">
          <p class="section-kicker">服务边界</p>
          <h2>温柔陪伴，也保持专业边界</h2>
          <p>心理支持需要诚实说明能力范围。MindBridge 的目标不是替你下结论，而是帮助你看清感受并找到合适的下一步。</p>
        </div>
        <div v-reveal="{ delay: 90 }" class="boundary-grid">
          <div class="boundary-column">
            <h3>MindBridge 可以提供</h3>
            <ul>
              <li><el-icon><CircleCheck /></el-icon>日常情绪记录与回顾</li>
              <li><el-icon><CircleCheck /></el-icon>AI 倾听与结构化梳理</li>
              <li><el-icon><CircleCheck /></el-icon>标准心理量表与结果说明</li>
              <li><el-icon><CircleCheck /></el-icon>必要时的人工跟进与转介</li>
            </ul>
          </div>
          <div class="boundary-column boundary-column-muted">
            <h3>MindBridge 不替代</h3>
            <ul>
              <li><span>—</span>精神科诊断与药物治疗</li>
              <li><span>—</span>线下心理咨询与危机处置</li>
              <li><span>—</span>医生的专业判断</li>
              <li><span>—</span>紧急情况下的即时救援</li>
            </ul>
          </div>
        </div>
      </section>

      <section id="faq" class="section faq-section">
        <div class="faq-layout">
          <div v-reveal class="section-intro faq-intro">
            <p class="section-kicker">常见问题</p>
            <h2>开始前，你可能想知道</h2>
            <p>如果还有疑问，可以在登录后通过“疏导师沟通”继续了解。</p>
          </div>

          <el-collapse v-reveal="{ delay: 100 }" accordion class="faq-list">
            <el-collapse-item name="1">
              <template #title>
                <span class="faq-question">MindBridge 能替代心理咨询师吗？</span>
                <el-icon class="faq-arrow"><ArrowDown /></el-icon>
              </template>
              <p>
                不能。MindBridge 是情绪记录与陪伴辅助工具，不提供诊断或治疗。
                如果你正处于严重心理困扰中，请优先寻求专业医生或当地心理援助机构的帮助。
              </p>
            </el-collapse-item>
            <el-collapse-item name="2">
              <template #title>
                <span class="faq-question">我的聊天记录安全吗？</span>
                <el-icon class="faq-arrow"><ArrowDown /></el-icon>
              </template>
              <p>
                对话内容按系统安全策略存储，疏导师在需要跟进时只查看必要的脱敏信息。
                请仍避免主动填写身份证号、住址等与情绪支持无关的敏感信息。
              </p>
            </el-collapse-item>
            <el-collapse-item name="3">
              <template #title>
                <span class="faq-question">情绪打卡有什么作用？</span>
                <el-icon class="faq-arrow"><ArrowDown /></el-icon>
              </template>
              <p>
                持续记录能帮助你看到情绪变化的上下文，而不是只记住最难受的一天。
                趋势和标签用于自我回顾，不作为医学诊断依据。
              </p>
            </el-collapse-item>
          </el-collapse>
        </div>
      </section>

      <section v-reveal class="closing-section">
        <div>
          <p class="section-kicker">从今天开始</p>
          <h2>先照顾好此刻的自己。</h2>
          <p>一次记录、一次对话，都是值得肯定的开始。</p>
        </div>
        <el-button type="primary" size="large" @click="goRegister">
          创建账号
          <el-icon class="button-arrow"><ArrowRight /></el-icon>
        </el-button>
      </section>
    </main>

    <footer v-reveal class="site-footer">
      <AppBrand subtitle="心灵桥梁" />
      <p>心理支持不是孤军奋战。遇到紧急危险，请立即联系当地急救或危机干预服务。</p>
      <span>© 2026 MindBridge</span>
    </footer>
  </div>
</template>

<style scoped>
.home-page {
  min-height: 100vh;
  color: var(--mb-text);
  background: var(--mb-bg);
}

.site-header {
  position: sticky;
  top: 0;
  z-index: 60;
  background: var(--mb-bg);
  border-bottom: 1px solid var(--mb-border);
}

.header-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: min(100% - 48px, 1180px);
  height: 72px;
  margin: 0 auto;
}

.brand-button {
  padding: 0;
  border: 0;
  background: transparent;
  cursor: pointer;
}

.site-nav {
  display: flex;
  align-items: center;
  gap: 28px;
  margin-left: 40px;
}

.site-nav a {
  color: var(--mb-text-secondary);
  font-size: 14px;
  text-decoration: none;
  transition: color var(--mb-motion);
}

.site-nav a:hover {
  color: var(--mb-primary);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}

.hero {
  display: grid;
  grid-template-columns: minmax(0, 0.95fr) minmax(420px, 1.05fr);
  gap: 64px;
  align-items: center;
  width: min(100% - 48px, 1180px);
  min-height: 700px;
  margin: 0 auto;
  padding: 76px 0 118px;
}

.eyebrow,
.section-kicker {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0 0 18px;
  color: var(--mb-primary);
  font-size: 13px;
  font-weight: 650;
  letter-spacing: 1.2px;
}

.eyebrow span {
  width: 22px;
  height: 1px;
  background: currentColor;
}

.hero h1 {
  margin: 0;
  font-family: "Noto Serif SC", "Songti SC", serif;
  font-size: clamp(48px, 5.1vw, 72px);
  font-weight: 600;
  line-height: 1.16;
  letter-spacing: -2.2px;
}

.hero h1 em {
  color: var(--mb-primary);
  font-style: normal;
}

.hero-lede {
  max-width: 550px;
  margin: 26px 0 0;
  color: var(--mb-text-secondary);
  font-size: 16px;
  line-height: 1.9;
}

.hero-actions {
  display: flex;
  align-items: center;
  gap: 22px;
  margin-top: 34px;
}

.hero-actions :deep(.el-button) {
  height: 46px;
  padding: 0 20px;
}

.button-arrow {
  margin-left: 7px;
}

.text-link {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  color: var(--mb-text);
  font-size: 14px;
  font-weight: 500;
  text-decoration: none;
  border-bottom: 1px solid var(--mb-border-strong);
  transition:
    color var(--mb-motion),
    border-color var(--mb-motion);
}

.text-link:hover {
  color: var(--mb-primary);
  border-color: var(--mb-primary);
}

.trust-list {
  display: flex;
  flex-wrap: wrap;
  gap: 12px 22px;
  margin: 34px 0 0;
  padding: 22px 0 0;
  border-top: 1px solid var(--mb-border);
  list-style: none;
}

.trust-list li {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--mb-text-muted);
  font-size: 13px;
}

.trust-list .el-icon {
  color: var(--mb-primary);
  font-size: 14px;
}

.hero-visual {
  position: relative;
  padding: 18px 0 44px;
}

.preview-shell {
  overflow: hidden;
  border: 1px solid var(--mb-border-strong);
  border-radius: 14px;
  background: var(--mb-card);
  box-shadow: 0 22px 60px rgba(31, 45, 42, 0.1);
}

.preview-topbar {
  display: flex;
  align-items: center;
  height: 48px;
  padding: 0 16px;
  border-bottom: 1px solid var(--mb-border);
  background: #faf8f3;
}

.window-dots {
  display: flex;
  gap: 5px;
}

.window-dots span {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #c9cec9;
}

.preview-label {
  margin-left: 14px;
  color: var(--mb-text-secondary);
  font-size: 13px;
  font-weight: 600;
}

.private-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-left: auto;
  color: var(--mb-text-muted);
  font-size: 13px;
}

.preview-content {
  padding: 26px;
}

.preview-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.preview-heading > div {
  display: grid;
  gap: 5px;
}

.preview-date {
  color: var(--mb-text-muted);
  font-size: 13px;
}

.preview-heading strong {
  font-size: 18px;
  font-weight: 600;
}

.mood-score {
  padding: 5px 10px;
  border-radius: 4px;
  color: var(--mb-primary-dark);
  background: var(--mb-primary-soft);
  font-size: 13px;
  font-weight: 600;
}

.conversation-preview {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-top: 24px;
}

.preview-avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  flex: 0 0 auto;
  border-radius: 8px;
  color: #fff;
  background: var(--mb-primary);
  font-size: 13px;
  font-weight: 700;
}

.assistant-bubble {
  max-width: 82%;
  padding: 12px 14px;
  border: 1px solid var(--mb-border);
  border-radius: 4px 12px 12px 12px;
  color: var(--mb-text-secondary);
  background: var(--mb-surface-muted);
  font-size: 13px;
  line-height: 1.75;
}

.user-bubble {
  width: fit-content;
  max-width: 78%;
  margin: 10px 0 0 auto;
  padding: 11px 14px;
  border-radius: 12px 4px 12px 12px;
  color: #fff;
  background: var(--mb-primary);
  font-size: 13px;
  line-height: 1.7;
}

.mood-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin-top: 18px;
}

.mood-tags span {
  padding: 5px 9px;
  border: 1px solid var(--mb-border);
  border-radius: 4px;
  color: var(--mb-text-muted);
  background: var(--mb-card);
  font-size: 13px;
}

.trend-preview {
  margin-top: 20px;
  padding-top: 18px;
  border-top: 1px solid var(--mb-border);
}

.trend-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
  color: var(--mb-text-secondary);
  font-size: 13px;
}

.trend-heading small {
  color: var(--mb-primary);
  font-size: 13px;
}

.trend-preview svg {
  display: block;
  width: 100%;
  height: 94px;
}

.trend-grid {
  fill: none;
  stroke: #e7ebe6;
  stroke-width: 1;
}

.trend-line {
  fill: none;
  stroke: var(--mb-primary);
  stroke-width: 2.5;
  stroke-linecap: round;
}

.privacy-note {
  position: absolute;
  right: -20px;
  bottom: 0;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 13px 16px;
  border: 1px solid var(--mb-border);
  border-radius: 10px;
  background: var(--mb-card);
  box-shadow: 0 12px 30px rgba(31, 45, 42, 0.09);
}

.privacy-note-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 8px;
  color: var(--mb-primary);
  background: var(--mb-primary-soft);
}

.privacy-note > span:last-child {
  display: grid;
  gap: 2px;
}

.privacy-note strong {
  font-size: 13px;
  font-weight: 600;
}

.privacy-note small {
  color: var(--mb-text-muted);
  font-size: 13px;
}

.trust-strip {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 1px;
  width: min(100% - 48px, 1180px);
  margin: 0 auto;
  border: 1px solid var(--mb-border);
  border-radius: 12px;
  background: var(--mb-border);
  overflow: hidden;
}

.trust-strip > div {
  display: grid;
  gap: 5px;
  padding: 24px 26px;
  background: var(--mb-card);
}

.trust-strip strong {
  font-size: 14px;
  font-weight: 600;
}

.trust-strip span {
  color: var(--mb-text-muted);
  font-size: 13px;
  line-height: 1.65;
}

.section {
  width: min(100% - 48px, 1180px);
  margin: 0 auto;
  padding: 112px 0;
}

.section-intro {
  max-width: 620px;
}

.section-intro h2,
.boundary-copy h2,
.closing-section h2 {
  margin: 0;
  font-family: "Noto Serif SC", "Songti SC", serif;
  font-size: clamp(32px, 3.4vw, 46px);
  font-weight: 600;
  line-height: 1.28;
  letter-spacing: -1px;
}

.section-intro > p:last-child {
  margin: 18px 0 0;
  color: var(--mb-text-secondary);
  font-size: 15px;
  line-height: 1.85;
}

.features-section {
  padding-bottom: 88px;
}

.feature-grid {
  display: grid;
  grid-template-columns: 1.12fr 0.88fr;
  grid-template-rows: repeat(2, minmax(220px, auto));
  gap: 16px;
  margin-top: 48px;
}

.feature-card {
  position: relative;
  padding: 28px;
  border: 1px solid var(--mb-border);
  border-radius: 12px;
  background: var(--mb-card);
}

.feature-card-primary {
  grid-row: span 2;
  display: flex;
  flex-direction: column;
  color: #eff6f2;
  background: var(--mb-sidebar);
  border-color: var(--mb-sidebar);
}

.feature-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  margin-bottom: 22px;
  border: 1px solid var(--mb-border);
  border-radius: 8px;
  color: var(--mb-primary);
  background: var(--mb-surface-muted);
  font-size: 18px;
}

.feature-card-primary .feature-icon {
  border-color: rgba(255, 255, 255, 0.14);
  color: #dcece6;
  background: rgba(255, 255, 255, 0.06);
}

.feature-card h3 {
  margin: 0 0 10px;
  font-size: 20px;
  font-weight: 600;
}

.feature-card p {
  max-width: 560px;
  margin: 0;
  color: var(--mb-text-muted);
  font-size: 14px;
  line-height: 1.8;
}

.feature-card-primary p {
  color: #aac2ba;
}

.feature-chat-card {
  margin-top: auto;
  padding-top: 36px;
}

.feature-chat-card > span,
.feature-chat-reply > span {
  color: #8fafaa;
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.4px;
}

.feature-chat-card > p,
.feature-chat-reply p {
  width: fit-content;
  max-width: 86%;
  margin: 7px 0 0;
  padding: 10px 12px;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 4px 10px 10px 10px;
  color: #d8e7e2;
  background: rgba(255, 255, 255, 0.05);
  font-size: 13px;
  line-height: 1.7;
}

.feature-chat-reply {
  margin-top: 16px;
  margin-left: 28px;
}

.feature-chat-reply p {
  border-color: transparent;
  background: rgba(147, 188, 175, 0.13);
}

.mini-chart {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  height: 92px;
  margin-top: 26px;
  padding-top: 16px;
  border-top: 1px solid var(--mb-border);
}

.mini-chart span {
  width: 100%;
  min-height: 12px;
  border-radius: 3px 3px 0 0;
  background: #b8cdc5;
}

.mini-chart span:nth-child(5),
.mini-chart span:nth-child(7) {
  background: var(--mb-primary);
}

.boundary-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  margin-top: 24px;
  padding: 8px 10px;
  border-radius: 4px;
  color: var(--mb-accent);
  background: #f8eee8;
  font-size: 13px;
}

.how-section {
  padding-top: 88px;
}

.section-intro-compact {
  max-width: 520px;
}

.step-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 28px;
  margin-top: 46px;
}

.step-item {
  padding-top: 22px;
  border-top: 1px solid var(--mb-border-strong);
}

.step-number {
  display: block;
  margin-bottom: 30px;
  color: var(--mb-primary);
  font-family: "Consolas", monospace;
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 1px;
}

.step-item h3 {
  margin: 0 0 10px;
  font-size: 18px;
  font-weight: 600;
}

.step-item p {
  margin: 0;
  color: var(--mb-text-muted);
  font-size: 14px;
  line-height: 1.8;
}

.boundary-section {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(520px, 1.1fr);
  gap: 70px;
  align-items: start;
  width: 100%;
  padding: 88px max(24px, calc((100vw - 1180px) / 2));
  border-top: 1px solid var(--mb-border);
  border-bottom: 1px solid var(--mb-border);
  background: #edeae2;
}

.boundary-copy > p:last-child {
  margin: 20px 0 0;
  color: var(--mb-text-secondary);
  font-size: 14px;
  line-height: 1.85;
}

.boundary-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 1px;
  border: 1px solid var(--mb-border-strong);
  border-radius: 12px;
  background: var(--mb-border-strong);
  overflow: hidden;
}

.boundary-column {
  padding: 24px;
  background: var(--mb-card);
}

.boundary-column-muted {
  background: #f8f5ee;
}

.boundary-column h3 {
  margin: 0 0 18px;
  font-size: 14px;
  font-weight: 600;
}

.boundary-column ul {
  display: grid;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.boundary-column li {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  color: var(--mb-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.boundary-column .el-icon {
  margin-top: 2px;
  color: var(--mb-primary);
  font-size: 14px;
  flex: 0 0 auto;
}

.boundary-column-muted li > span {
  color: var(--mb-text-muted);
}

.faq-section {
  padding-bottom: 96px;
}

.faq-layout {
  display: grid;
  grid-template-columns: minmax(280px, 0.72fr) minmax(0, 1.28fr);
  gap: 70px;
  align-items: start;
}

.faq-intro {
  position: sticky;
  top: 104px;
}

.faq-list {
  border-top: 1px solid var(--mb-border-strong);
  border-bottom: 1px solid var(--mb-border-strong);
}

.faq-list :deep(.el-collapse-item__header) {
  height: auto;
  min-height: 72px;
  padding: 18px 4px;
  border-bottom-color: var(--mb-border);
  background: transparent;
  color: var(--mb-text);
  font-size: 14px;
  font-weight: 550;
}

.faq-list :deep(.el-collapse-item__header:hover) {
  color: var(--mb-primary);
}

.faq-list :deep(.el-collapse-item__wrap) {
  border-bottom-color: var(--mb-border);
  background: transparent;
}

.faq-list :deep(.el-collapse-item__content) {
  padding: 0 40px 22px 4px;
  color: var(--mb-text-secondary);
  font-size: 14px;
  line-height: 1.85;
}

.faq-list :deep(.el-collapse-item__content p) {
  margin: 0;
}

.faq-question {
  flex: 1;
  text-align: left;
}

.faq-arrow {
  margin-left: 16px;
  color: var(--mb-text-muted);
}

.closing-section {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 30px;
  width: min(100% - 48px, 1180px);
  margin: 0 auto 104px;
  padding: 48px 52px;
  border: 1px solid var(--mb-border);
  border-radius: 12px;
  background: var(--mb-card);
}

.closing-section h2 {
  font-size: clamp(28px, 3vw, 40px);
}

.closing-section p:last-child {
  margin: 12px 0 0;
  color: var(--mb-text-muted);
  font-size: 14px;
}

.closing-section :deep(.el-button) {
  height: 46px;
  padding: 0 20px;
  flex: 0 0 auto;
}

.site-footer {
  display: grid;
  grid-template-columns: auto 1fr auto;
  gap: 28px;
  align-items: center;
  width: min(100% - 48px, 1180px);
  margin: 0 auto;
  padding: 28px 0 34px;
  border-top: 1px solid var(--mb-border);
}

.site-footer p {
  margin: 0;
  color: var(--mb-text-muted);
  font-size: 13px;
  line-height: 1.7;
  text-align: center;
}

.site-footer > span {
  color: var(--mb-text-muted);
  font-size: 13px;
}

/* Layered parallax backdrop */
.hero {
  position: relative;
  isolation: isolate;
}

.hero-backdrop {
  position: absolute;
  top: -80px;
  right: 0;
  left: 0;
  z-index: 0;
  height: 900px;
  overflow: hidden;
  pointer-events: none;
  will-change: transform;
}

.hero-backdrop svg {
  width: 100%;
  height: 100%;
}

.bridge-line {
  fill: none;
  vector-effect: non-scaling-stroke;
}

.bridge-line-main {
  stroke: #b8c6bf;
  stroke-width: 1.15;
  opacity: 0.52;
}

.bridge-line-soft {
  stroke: #cbd4cf;
  stroke-width: 1;
  opacity: 0.32;
}

.bridge-line-grid {
  stroke: #d8ddd8;
  stroke-width: 0.75;
  opacity: 0.24;
}

.hero-copy,
.hero-visual {
  position: relative;
  z-index: 1;
}

.hero-copy {
  will-change: transform;
}

.hero-visual {
  --parallax-y: 0px;
  will-change: transform;
}
/* Homepage motion */
.hero-copy > * { animation: mb-home-rise 0.55s cubic-bezier(0.22, 0.8, 0.3, 1) both; }
.hero-copy > *:nth-child(1) { animation-delay: 0.04s; }
.hero-copy > *:nth-child(2) { animation-delay: 0.1s; }
.hero-copy > *:nth-child(3) { animation-delay: 0.16s; }
.hero-copy > *:nth-child(4) { animation-delay: 0.22s; }
.hero-copy > *:nth-child(5) { animation-delay: 0.28s; }
.hero-visual { animation: mb-home-in 0.75s 0.18s cubic-bezier(0.22, 0.8, 0.3, 1) both; }
.site-nav a { position: relative; }
.site-nav a::after { content: ""; position: absolute; right: 0; bottom: -5px; left: 0; height: 1px; background: currentColor; transform: scaleX(0); transform-origin: right; transition: transform 0.2s ease; }
.site-nav a:hover::after { transform: scaleX(1); transform-origin: left; }
.trend-line { stroke-dasharray: 900; stroke-dashoffset: 900; animation: mb-chart-draw 1.5s 0.6s ease forwards; }
.privacy-note { animation: mb-soft-float 4.2s ease-in-out infinite alternate; }
.button-arrow { transition: transform 0.16s ease; }
.hero-actions :deep(.el-button:hover) .button-arrow,
.closing-section :deep(.el-button:hover) .button-arrow { transform: translateX(3px); }
.feature-card, .step-item, .trust-strip > div { transition: border-color 0.18s ease, background-color 0.18s ease, transform 0.18s ease; }
.feature-card:hover { transform: translateY(-2px); border-color: var(--mb-border-strong); }
.trust-strip > div:hover { background: #fdfbf6; }
@keyframes mb-home-rise { from { opacity: 0; transform: translateY(12px); } to { opacity: 1; transform: translateY(0); } }
@keyframes mb-home-in { from { opacity: 0; transform: translate3d(0, calc(16px + var(--parallax-y, 0px)), 0) scale(0.985); } to { opacity: 1; transform: translate3d(0, var(--parallax-y, 0px), 0) scale(1); } }
@keyframes mb-chart-draw { to { stroke-dashoffset: 0; } }
/* Re-triggered module reveals */
.reveal {
  opacity: 0;
  transform: translate3d(0, 44px, 0) scale(0.985);
  transition:
    opacity 0.48s ease,
    transform 0.62s cubic-bezier(0.22, 0.8, 0.3, 1);
  transition-delay: 0ms;
  will-change: opacity, transform;
}

.reveal.is-revealed {
  opacity: 1;
  transform: translate3d(0, 0, 0) scale(1);
  transition-delay: var(--reveal-delay, 0ms);
}

.boundary-copy.reveal {
  transform: translate3d(-34px, 24px, 0);
}

.boundary-copy.reveal.is-revealed {
  transform: translate3d(0, 0, 0);
}

.boundary-grid.reveal,
.faq-list.reveal {
  transform: translate3d(34px, 24px, 0);
}

.boundary-grid.reveal.is-revealed,
.faq-list.reveal.is-revealed {
  transform: translate3d(0, 0, 0);
}

.faq-intro.reveal {
  transform: translate3d(-30px, 20px, 0);
}

.faq-intro.reveal.is-revealed {
  transform: translate3d(0, 0, 0);
}

.trust-strip.reveal {
  transform: translate3d(0, 34px, 0) scale(0.99);
}

.trust-strip.reveal.is-revealed {
  transform: translate3d(0, 0, 0) scale(1);
}

@media (prefers-reduced-motion: reduce) {
  .reveal,
  .reveal.is-revealed {
    opacity: 1;
    transform: none;
    transition: none;
  }
}
@media (max-width: 1040px) {
  .site-nav {
    display: none;
  }

  .hero {
    grid-template-columns: 1fr;
    gap: 44px;
    padding-top: 64px;
  }

  .hero-copy {
    max-width: 760px;
  }

  .hero-visual {
    max-width: 680px;
  }

  .feature-grid {
    grid-template-columns: 1fr;
    grid-template-rows: auto;
  }

  .feature-card-primary {
    grid-row: auto;
  }

  .boundary-section {
    grid-template-columns: 1fr;
    gap: 40px;
  }

  .faq-layout {
    grid-template-columns: 1fr;
    gap: 38px;
  }

  .faq-intro {
    position: static;
  }
}

@media (max-width: 760px) {
  .hero-backdrop { opacity: 0.62; }

  .header-inner,
  .hero,
  .trust-strip,
  .section,
  .closing-section,
  .site-footer {
    width: min(100% - 32px, 1180px);
  }

  .header-inner {
    height: 64px;
  }

  .header-actions :deep(.el-button:first-child) {
    display: none;
  }

  .hero {
    min-height: auto;
    padding: 48px 0 64px;
  }

  .hero h1 {
    font-size: clamp(40px, 12vw, 54px);
    letter-spacing: -1.4px;
  }

  .hero-lede {
    font-size: 14px;
  }

  .hero-actions {
    align-items: flex-start;
    flex-direction: column;
    gap: 18px;
  }

  .trust-list {
    display: grid;
  }

  .preview-content {
    padding: 18px;
  }

  .privacy-note {
    right: 8px;
  }

  .trust-strip {
    grid-template-columns: 1fr;
  }

  .section {
    padding: 76px 0;
  }

  .feature-card {
    padding: 22px;
  }

  .step-grid {
    grid-template-columns: 1fr;
    gap: 30px;
  }

  .step-number {
    margin-bottom: 16px;
  }

  .boundary-section {
    padding: 72px 16px;
  }

  .boundary-grid {
    grid-template-columns: 1fr;
  }

  .faq-list :deep(.el-collapse-item__header) {
    min-height: 64px;
    font-size: 14px;
  }

  .closing-section {
    align-items: flex-start;
    flex-direction: column;
    margin-bottom: 72px;
    padding: 30px 24px;
  }

  .site-footer {
    grid-template-columns: 1fr;
    justify-items: start;
    gap: 16px;
  }

  .site-footer p {
    text-align: left;
  }
}
</style>