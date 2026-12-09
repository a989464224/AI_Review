<script setup lang="ts">
import type { DashboardUserDetail } from '../../types/dashboard'
import {
  formatBytes,
  formatTokens,
  formatPercent,
  sceneLabel,
} from '../../utils/dashboard'
import UsageBar from './UsageBar.vue'

const props = withDefaults(
  defineProps<{
    detail: DashboardUserDetail | null
    loading: boolean
    /** 是否显示右上角关闭按钮（嵌入页面内嵌使用时传 false）。 */
    closable?: boolean
    /** 嵌入模式：去掉自身的卡片描边与内边距。 */
    flat?: boolean
  }>(),
  { closable: true, flat: false },
)

const emit = defineEmits<{ (e: 'close'): void }>()

/** 场景配色沿用主题语义色，保证与全站一致。 */
function sceneColor(index: number): string {
  const palette = ['var(--accent)', 'var(--success)', 'var(--warning)', 'var(--fg-subtle)']
  return palette[index % palette.length]
}
</script>

<template>
  <aside class="detail" :class="{ 'detail--flat': props.flat }" aria-label="用户资源详情">
    <header class="detail__head">
      <div>
        <p class="detail__eyebrow">用户详情</p>
        <h2 class="detail__title">
          {{ detail?.user.nickname ?? detail?.user.username ?? '—' }}
        </h2>
        <p v-if="detail !== null" class="detail__sub">
          @{{ detail.user.username }} · 累计调用 {{ detail.user.callCount }} 次
        </p>
      </div>
      <button v-if="closable" type="button" class="detail__close" aria-label="关闭" @click="emit('close')">✕</button>
    </header>

    <div v-if="loading" class="detail__empty">加载中…</div>
    <div v-else-if="detail === null" class="detail__empty">点击左侧用户查看详情</div>

    <template v-else>
      <section class="detail__block">
        <div class="detail__row">
          <span>Token 用量</span>
          <strong>{{ formatTokens(detail.user.tokenUsed) }}</strong>
        </div>
        <UsageBar :percent="detail.user.tokenPercent" />
        <div class="detail__row detail__row--muted">
          <span>剩余 {{ formatTokens(detail.user.tokenRemaining) }}</span>
          <span>额度 {{ formatTokens(detail.user.tokenQuota) }}（{{ formatPercent(detail.user.tokenPercent) }}）</span>
        </div>
      </section>

      <section class="detail__block">
        <div class="detail__row">
          <span>存储占用</span>
          <strong>{{ formatBytes(detail.user.storageUsed) }}</strong>
        </div>
        <UsageBar :percent="detail.user.storagePercent" />
        <div class="detail__row detail__row--muted">
          <span>剩余 {{ formatBytes(detail.user.storageRemaining) }}</span>
          <span>额度 {{ formatBytes(detail.user.storageQuota) }}</span>
        </div>
      </section>

      <section class="detail__block">
        <h3 class="detail__label">场景分布</h3>
        <div v-if="detail.scenes.length === 0" class="detail__empty detail__empty--small">
          还没有调用记录
        </div>
        <ul v-else class="detail__scenes">
          <li v-for="(scene, index) in detail.scenes" :key="scene.scene" class="detail__scene">
            <span class="detail__dot" :style="{ background: sceneColor(index) }" />
            <span class="detail__scene-name">{{ sceneLabel(scene.scene) }}</span>
            <span class="detail__scene-value">{{ formatTokens(scene.tokens) }}</span>
            <span class="detail__scene-calls">{{ scene.calls }} 次</span>
          </li>
        </ul>
      </section>

      <section class="detail__block">
        <h3 class="detail__label">最近调用</h3>
        <ul v-if="detail.recent.length > 0" class="detail__recent">
          <li v-for="(call, index) in detail.recent" :key="index" class="detail__call">
            <span class="detail__call-scene">{{ sceneLabel(call.scene) }}</span>
            <span class="detail__call-model">{{ call.model }}</span>
            <span class="detail__call-tokens">{{ formatTokens(call.tokens) }}</span>
            <time class="detail__call-time">{{ call.createdAt.slice(5, 16) }}</time>
          </li>
        </ul>
        <div v-else class="detail__empty detail__empty--small">暂无记录</div>
      </section>
    </template>
  </aside>
</template>

<style scoped>
.detail {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  height: 100%;
  padding: var(--space-5);
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-xs);
}

/* 嵌入卡片内部使用时去掉自身容器样式，避免双层描边 */
.detail--flat {
  padding: 0;
  background: transparent;
  border: 0;
  border-radius: 0;
  box-shadow: none;
}

.detail__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
}

.detail__eyebrow {
  margin: 0 0 4px;
  font-size: 11px;
  letter-spacing: 0.14em;
  text-transform: uppercase;
  color: var(--fg-subtle);
}

.detail__title {
  margin: 0;
  font-size: 18px;
  color: var(--fg);
}

.detail__sub {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--fg-subtle);
}

.detail__close {
  width: 28px;
  height: 28px;
  color: var(--fg-subtle);
  background: transparent;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  cursor: pointer;
}

.detail__close:hover {
  color: var(--fg);
  background: var(--bg-hover);
}

.detail__block {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding-bottom: var(--space-4);
  border-bottom: 1px dashed var(--border);
}

.detail__block:last-child {
  border-bottom: 0;
  padding-bottom: 0;
}

.detail__row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-3);
  font-size: 13px;
  color: var(--fg-muted);
}

.detail__row strong {
  font-size: 16px;
  color: var(--fg);
  font-variant-numeric: tabular-nums;
}

.detail__row--muted {
  font-size: 11px;
  color: var(--fg-subtle);
}

.detail__label {
  margin: 0;
  font-size: 12px;
  font-weight: 600;
  color: var(--fg-muted);
}

.detail__scenes,
.detail__recent {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.detail__scene,
.detail__call {
  display: grid;
  grid-template-columns: auto 1fr auto auto;
  align-items: center;
  gap: var(--space-2);
  font-size: 12px;
  color: var(--fg-muted);
}

.detail__dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.detail__scene-value,
.detail__scene-calls,
.detail__call-tokens {
  font-variant-numeric: tabular-nums;
  color: var(--fg);
}

.detail__call-scene {
  color: var(--fg);
}

.detail__call-model {
  font-size: 11px;
  color: var(--fg-subtle);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail__call-time {
  font-size: 11px;
  color: var(--fg-subtle);
  font-variant-numeric: tabular-nums;
}

.detail__empty {
  padding: var(--space-6) 0;
  text-align: center;
  font-size: 12px;
  color: var(--fg-subtle);
}

.detail__empty--small {
  padding: var(--space-3) 0;
}
</style>
