<script setup lang="ts">
import '../../styles/auth.css'

// 登录、注册、找回密码共用外壳。左侧展示产品的真实形态：一个笔记与知识库的界面预览。
// showPassword / passwordLength / isTyping 仅为兼容既有调用保留，不再驱动任何装饰动画。
withDefaults(
  defineProps<{
    title: string
    subtitle?: string
    showPassword?: boolean
    passwordLength?: number
    isTyping?: boolean
  }>(),
  { showPassword: false, passwordLength: 0, isTyping: false },
)
</script>

<template>
  <div class="auth-page">
    <!-- 左侧品牌区：真实的产品预览，而非装饰插画 -->
    <section class="auth-brand" aria-hidden="true">
      <div class="auth-brand-top">
        <span class="auth-mark">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round">
            <path d="M5 4.5A1.5 1.5 0 0 1 6.5 3H15l4 4v12.5A1.5 1.5 0 0 1 17.5 21h-11A1.5 1.5 0 0 1 5 19.5z" />
            <path d="M15 3v4h4" />
            <path d="M8.5 11h7M8.5 14.5h7M8.5 18h4" />
          </svg>
        </span>
        <span>备忘录</span>
      </div>

      <div class="auth-brand-stage">
        <div class="auth-preview">
          <div class="auth-preview-bar">
            <span class="auth-preview-dot"></span>
            <span class="auth-preview-dot"></span>
            <span class="auth-preview-dot"></span>
            <span class="auth-preview-path">/ 知识库 / 产品笔记</span>
          </div>
          <div class="auth-preview-body">
            <aside class="auth-preview-side">
              <div class="auth-preview-side-label">笔记</div>
              <div class="auth-preview-row is-current">
                <span class="auth-index-dot is-ready"></span>
                <span>产品需求记录</span>
              </div>
              <div class="auth-preview-row">
                <span class="auth-index-dot is-ready"></span>
                <span>会议纪要</span>
              </div>
              <div class="auth-preview-row">
                <span class="auth-index-dot is-pending"></span>
                <span>读书摘录</span>
              </div>
              <div class="auth-preview-side-label">知识库</div>
              <div class="auth-preview-row">
                <span class="auth-preview-folder"></span>
                <span>团队手册</span>
              </div>
              <div class="auth-preview-row">
                <span class="auth-preview-folder"></span>
                <span>项目档案</span>
              </div>
            </aside>
            <div class="auth-preview-doc">
              <div class="auth-preview-doc-head">
                <span class="auth-preview-doc-title">产品需求记录</span>
                <span class="auth-index-tag"><span class="auth-index-dot is-ready"></span>已索引</span>
              </div>
              <div class="auth-preview-line auth-preview-line--h"></div>
              <div class="auth-preview-line"></div>
              <div class="auth-preview-line"></div>
              <div class="auth-preview-line auth-preview-line--short"></div>
              <div class="auth-preview-code">
                <span class="auth-preview-code-key">##</span> 本周决定
              </div>
              <div class="auth-preview-line"></div>
              <div class="auth-preview-line auth-preview-line--short"></div>
            </div>
          </div>
        </div>
      </div>

      <p class="auth-brand-foot">笔记与知识库 · 自托管，数据留在自己手里</p>
    </section>

    <!-- 右侧表单区 -->
    <section class="auth-panel">
      <div class="auth-card">
        <div class="auth-mobile-brand">
          <span class="auth-mark">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round">
              <path d="M5 4.5A1.5 1.5 0 0 1 6.5 3H15l4 4v12.5A1.5 1.5 0 0 1 17.5 21h-11A1.5 1.5 0 0 1 5 19.5z" />
              <path d="M15 3v4h4" />
              <path d="M8.5 11h7M8.5 14.5h7M8.5 18h4" />
            </svg>
          </span>
          <span>备忘录</span>
        </div>

        <header class="auth-head">
          <h1>{{ title }}</h1>
          <p v-if="subtitle">{{ subtitle }}</p>
        </header>

        <slot />
      </div>
    </section>
  </div>
</template>
