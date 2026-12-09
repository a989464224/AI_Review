<script setup lang="ts">
import { computed } from 'vue'
import type { DashboardUserDetail } from '../../types/dashboard'
import { formatTokens, sceneLabel } from '../../utils/dashboard'

/**
 * 个人用量明细：左右两栏展示「场景分布」与「最近调用」。
 *
 * <p>刻意不含用户信息与额度进度——那些已经在上方 KPI 卡里，重复展示只会挤占版面。
 */
const props = defineProps<{
  detail: DashboardUserDetail | null
  loading: boolean
}>()

const totalTokens = computed(() => {
  const scenes = props.detail?.scenes ?? []
  return scenes.reduce((sum, scene) => sum + scene.tokens, 0)
})

/** 场景按占比排序展示，条形宽度即份额。 */
const scenes = computed(() => {
  const rows = props.detail?.scenes ?? []
  return rows.map((scene) => ({
    ...scene,
    label: sceneLabel(scene.scene),
    share: totalTokens.value === 0 ? 0 : (scene.tokens * 100) / totalTokens.value,
  }))
})

const recent = computed(() => props.detail?.recent ?? [])

const SCENE_COLORS = ['var(--accent)', 'var(--success)', 'var(--warning)', 'var(--fg-subtle)']

function sceneColor(index: number): string {
  return SCENE_COLORS[index % SCENE_COLORS.length]
}

function shortTime(value: string): string {
  // 后端返回 "2026-12-09 16:41:43"，列表里只保留 月-日 时:分
  return value.length >= 16 ? value.slice(5, 16) : value
}
</script>

<template>
  <div v-if="loading" class="mine__empty">加载中…</div>
  <div v-else-if="detail === null" class="mine__empty">暂无数据</div>

  <div v-else class="mine">
    <section class="mine__col" aria-label="场景分布">
      <h3 class="mine__label">场景分布</h3>
      <p v-if="scenes.length === 0" class="mine__empty mine__empty--small">
        还没有调用记录，去「问答」提几个问题就会出现在这里。
      </p>
      <ul v-else class="mine__scenes">
        <li v-for="(scene, index) in scenes" :key="scene.scene" class="mine__scene">
          <span class="mine__dot" :style="{ background: sceneColor(index) }" />
          <span class="mine__scene-name">{{ scene.label }}</span>
          <span class="mine__scene-tokens">{{ formatTokens(scene.tokens) }}</span>
          <span class="mine__scene-calls">{{ scene.calls }} 次</span>
          <span class="mine__track">
            <span class="mine__fill" :style="{ width: `${scene.share}%`, background: sceneColor(index) }" />
          </span>
        </li>
      </ul>
    </section>

    <section class="mine__col" aria-label="最近调用">
      <h3 class="mine__label">最近调用</h3>
      <p v-if="recent.length === 0" class="mine__empty mine__empty--small">暂无调用记录。</p>
      <ol v-else class="mine__recent">
        <li v-for="(call, index) in recent" :key="index" class="mine__call">
          <time class="mine__call-time">{{ shortTime(call.createdAt) }}</time>
          <span class="mine__call-scene">{{ sceneLabel(call.scene) }}</span>
          <span class="mine__call-model">{{ call.model }}</span>
          <span class="mine__call-tokens">{{ formatTokens(call.tokens) }}</span>
        </li>
      </ol>
    </section>
  </div>
</template>

<style scoped>
.mine {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: var(--space-6);
}

.mine__col {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

/* 两栏之间加一条发丝线，比空白更清楚地分隔 */
.mine__col + .mine__col {
  padding-left: var(--space-6);
  border-left: 1px solid var(--border);
}

.mine__label {
  margin: 0;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--fg-subtle);
}

.mine__scenes,
.mine__recent {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.mine__scene {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto auto;
  grid-template-rows: auto auto;
  align-items: center;
  gap: 4px 8px;
  font-size: 13px;
}

.mine__dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}

.mine__scene-name {
  color: var(--fg);
}

.mine__scene-tokens {
  font-variant-numeric: tabular-nums;
  color: var(--fg);
  font-weight: 600;
}

.mine__scene-calls {
  font-size: 11px;
  color: var(--fg-subtle);
}

.mine__track {
  grid-column: 2 / -1;
  height: 4px;
  overflow: hidden;
  background: var(--bg-soft);
  border-radius: var(--radius-pill);
}

.mine__fill {
  display: block;
  height: 100%;
  border-radius: var(--radius-pill);
  transition: width 320ms ease;
}

.mine__call {
  display: grid;
  grid-template-columns: auto auto minmax(0, 1fr) auto;
  align-items: baseline;
  gap: 10px;
  font-size: 12px;
}

.mine__call-time {
  font-variant-numeric: tabular-nums;
  color: var(--fg-subtle);
}

.mine__call-scene {
  color: var(--fg-muted);
}

.mine__call-model {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11px;
  color: var(--fg-subtle);
}

.mine__call-tokens {
  font-variant-numeric: tabular-nums;
  color: var(--fg);
}

.mine__empty {
  padding: var(--space-6) 0;
  text-align: center;
  font-size: 12px;
  color: var(--fg-subtle);
}

.mine__empty--small {
  padding: var(--space-3) 0;
  text-align: left;
}

@media (max-width: 900px) {
  .mine {
    grid-template-columns: minmax(0, 1fr);
  }

  .mine__col + .mine__col {
    padding-left: 0;
    padding-top: var(--space-4);
    border-left: 0;
    border-top: 1px solid var(--border);
  }
}
</style>
