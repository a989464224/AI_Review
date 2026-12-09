<script setup lang="ts">
/** 大屏卡片外壳：标题 + 右侧操作区 + 内容插槽，统一间距与描边。 */
defineProps<{
  title: string
  subtitle?: string
}>()
</script>

<template>
  <section class="dash-card">
    <header class="dash-card__head">
      <div class="dash-card__text">
        <h2 class="dash-card__title">{{ title }}</h2>
        <p v-if="subtitle !== undefined && subtitle !== ''" class="dash-card__sub">{{ subtitle }}</p>
      </div>
      <div class="dash-card__extra">
        <slot name="extra" />
      </div>
    </header>
    <div class="dash-card__body">
      <slot />
    </div>
  </section>
</template>

<style scoped>
.dash-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  min-width: 0;
  padding: var(--space-5);
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-xs);
}

.dash-card__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
}

.dash-card__text {
  min-width: 0;
}

.dash-card__title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.02em;
  color: var(--fg);
}

.dash-card__sub {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--fg-subtle);
}

.dash-card__extra {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-shrink: 0;
}

.dash-card__body {
  min-width: 0;
  flex: 1;
}
</style>
