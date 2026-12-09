<script setup lang="ts">
import type { DashboardUserRow, UserSort } from '../../types/dashboard'
import { formatActiveAt, formatBytes, formatTokens } from '../../utils/dashboard'
import UsageBar from './UsageBar.vue'

const props = defineProps<{
  rows: DashboardUserRow[]
  sort: UserSort
  order: 'asc' | 'desc'
  selectedId: number | null
  loading: boolean
}>()

const emit = defineEmits<{
  (e: 'update:sort', value: UserSort): void
  (e: 'update:order', value: 'asc' | 'desc'): void
  (e: 'select', userId: number): void
}>()

const sorts: { key: UserSort; label: string }[] = [
  { key: 'token', label: 'Token' },
  { key: 'storage', label: '存储' },
  { key: 'calls', label: '调用次数' },
]

function toggleSort(key: UserSort): void {
  if (props.sort === key) {
    emit('update:order', props.order === 'desc' ? 'asc' : 'desc')
    return
  }
  emit('update:sort', key)
  emit('update:order', 'desc')
}

function valueOf(row: DashboardUserRow): string {
  if (props.sort === 'storage') return formatBytes(row.storageUsed)
  if (props.sort === 'calls') return `${row.callCount} 次`
  return formatTokens(row.tokenUsed)
}
</script>

<template>
  <div class="rank">
    <div class="rank__tabs" role="tablist" aria-label="排序依据">
      <button
        v-for="item in sorts"
        :key="item.key"
        type="button"
        role="tab"
        class="rank__tab"
        :class="{ 'is-active': sort === item.key }"
        :aria-selected="sort === item.key"
        @click="toggleSort(item.key)"
      >
        {{ item.label }}
        <span v-if="sort === item.key" class="rank__arrow">{{ order === 'desc' ? '↓' : '↑' }}</span>
      </button>
    </div>

    <div v-if="loading" class="rank__empty">加载中…</div>
    <div v-else-if="rows.length === 0" class="rank__empty">没有匹配的用户</div>

    <ol v-else class="rank__list">
      <li
        v-for="(row, index) in rows"
        :key="row.userId"
        class="rank__item"
        :class="{ 'is-selected': selectedId === row.userId }"
      >
        <button type="button" class="rank__button" @click="emit('select', row.userId)">
          <span class="rank__index" :class="{ 'is-top': index < 3 }">{{ index + 1 }}</span>
          <span class="rank__main">
            <span class="rank__name">
              {{ row.nickname ?? row.username }}
              <span class="rank__username">@{{ row.username }}</span>
            </span>
            <span class="rank__meta">
              <span class="rank__metric">{{ valueOf(row) }}</span>
              <span class="rank__dot">·</span>
              <span>{{ formatActiveAt(row.lastActiveAt) }}</span>
            </span>
            <UsageBar
              :percent="sort === 'storage' ? row.storagePercent : row.tokenPercent"
              class="rank__bar"
            />
          </span>
        </button>
      </li>
    </ol>
  </div>
</template>

<style scoped>
.rank {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  min-width: 0;
}

.rank__tabs {
  display: inline-flex;
  gap: 2px;
  padding: 3px;
  background: var(--bg-soft);
  border-radius: var(--radius);
  align-self: flex-start;
}

.rank__tab {
  padding: 6px 12px;
  font-size: 12px;
  color: var(--fg-muted);
  background: transparent;
  border: 0;
  border-radius: calc(var(--radius) - 2px);
  cursor: pointer;
}

.rank__tab.is-active {
  color: var(--fg);
  background: var(--bg);
  box-shadow: var(--shadow-xs);
}

.rank__arrow {
  font-size: 11px;
  color: var(--accent);
}

.rank__list {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
  padding: 0;
  list-style: none;
  max-height: 420px;
  overflow-y: auto;
}

.rank__item {
  border-radius: var(--radius);
}

.rank__item.is-selected {
  background: var(--accent-soft);
}

.rank__button {
  display: flex;
  gap: var(--space-3);
  width: 100%;
  padding: var(--space-2) var(--space-3);
  text-align: left;
  background: transparent;
  border: 0;
  border-radius: var(--radius);
  cursor: pointer;
}

.rank__button:hover {
  background: var(--bg-hover);
}

.rank__index {
  flex-shrink: 0;
  width: 22px;
  height: 22px;
  display: grid;
  place-items: center;
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  color: var(--fg-subtle);
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
}

.rank__index.is-top {
  color: var(--accent);
  border-color: var(--accent);
  background: var(--accent-soft);
}

.rank__main {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
  min-width: 0;
}

.rank__name {
  font-size: 13px;
  color: var(--fg);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank__username {
  font-size: 11px;
  color: var(--fg-subtle);
}

.rank__meta {
  display: flex;
  gap: 6px;
  font-size: 11px;
  color: var(--fg-subtle);
}

.rank__metric {
  font-variant-numeric: tabular-nums;
  color: var(--fg-muted);
}

.rank__bar {
  margin-top: 2px;
}

.rank__empty {
  padding: var(--space-8) 0;
  text-align: center;
  font-size: 13px;
  color: var(--fg-subtle);
}
</style>
