<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import {
  TASK_TEXT_MAX,
  appendTask,
  dayKey,
  parseTasks,
  serializeTasks,
  taskStats,
  type TodoTask,
} from '../../utils/todayTasks'

const STORAGE_KEY = 'aireview.today-tasks'

const today = ref(dayKey())
const tasks = ref<TodoTask[]>([])
const draft = ref('')
const storageBlocked = ref(false)
const listEl = ref<HTMLElement | null>(null)

const stats = computed(() => taskStats(tasks.value))
const allDone = computed(() => stats.value.total > 0 && stats.value.done === stats.value.total)
const canSubmit = computed(() => draft.value.trim() !== '')

let idSeed = 0
function nextId(): string {
  idSeed += 1
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') return crypto.randomUUID()
  return `task-${Date.now().toString(36)}-${idSeed}`
}

/** 写入失败（隐私模式/配额用尽）时降级为仅内存编辑，不阻断交互。 */
function persist(): void {
  try {
    window.localStorage.setItem(STORAGE_KEY, serializeTasks(tasks.value, today.value))
    storageBlocked.value = false
  } catch {
    storageBlocked.value = true
  }
}

/** 跨过零点后旧数据失效，避免昨天的事项混进今天。 */
function syncDay(): void {
  const current = dayKey()
  if (current === today.value) return
  today.value = current
  tasks.value = []
  draft.value = ''
  persist()
}

function onVisibility(): void {
  if (document.visibilityState === 'visible') syncDay()
}

onMounted(() => {
  today.value = dayKey()
  try {
    tasks.value = parseTasks(window.localStorage.getItem(STORAGE_KEY), today.value)
  } catch {
    tasks.value = []
    storageBlocked.value = true
  }
  window.addEventListener('focus', syncDay)
  document.addEventListener('visibilitychange', onVisibility)
})

onBeforeUnmount(() => {
  window.removeEventListener('focus', syncDay)
  document.removeEventListener('visibilitychange', onVisibility)
})

function add(): void {
  if (!canSubmit.value) return
  syncDay()
  tasks.value = appendTask(tasks.value, draft.value, nextId())
  draft.value = ''
  persist()
  // 新事项追加在末尾，列表受限高时滚到底部保证可见
  void nextTick(() => {
    const element = listEl.value
    if (element !== null) element.scrollTop = element.scrollHeight
  })
}

function toggle(id: string): void {
  syncDay()
  tasks.value = tasks.value.map((task) => (task.id === id ? { ...task, done: !task.done } : task))
  persist()
}

function remove(id: string): void {
  tasks.value = tasks.value.filter((task) => task.id !== id)
  persist()
}
</script>

<template>
  <section class="tasks" aria-label="今日待办">
    <header class="head">
      <h2 class="title">
        <svg
          class="icon"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="1.8"
          stroke-linecap="round"
          stroke-linejoin="round"
          aria-hidden="true"
        >
          <path d="M4 7.5 6.5 10 11 5.5" />
          <path d="M4 17.5 6.5 20 11 15.5" />
          <path d="M14 7.5h6M14 17.5h6" />
        </svg>
        今日待办
      </h2>
      <span class="count" :class="{ all: allDone }" aria-live="polite">
        {{ stats.done }}/{{ stats.total }}
      </span>
    </header>

    <ul v-if="tasks.length > 0" ref="listEl" class="list">
      <li v-for="task in tasks" :key="task.id" :class="['task', { done: task.done }]">
        <button
          class="check"
          type="button"
          role="checkbox"
          :aria-checked="task.done"
          :aria-label="`${task.done ? '标记为未完成' : '标记为已完成'}：${task.text}`"
          @click="toggle(task.id)"
        >
          <svg
            v-if="task.done"
            viewBox="0 0 16 16"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <path d="m3 8.5 3 3 7-7" />
          </svg>
        </button>
        <span class="text" :title="task.text">{{ task.text }}</span>
        <button class="remove" type="button" :aria-label="`删除事项：${task.text}`" @click="remove(task.id)">
          ×
        </button>
      </li>
    </ul>

    <p v-else class="empty">今天还没有待办</p>

    <form class="add" @submit.prevent="add">
      <input
        v-model="draft"
        class="input"
        type="text"
        :maxlength="TASK_TEXT_MAX"
        placeholder="添加一件事，回车确认"
        aria-label="新待办内容"
      />
      <button class="submit" type="submit" :disabled="!canSubmit" aria-label="添加待办">
        <svg
          viewBox="0 0 16 16"
          fill="none"
          stroke="currentColor"
          stroke-width="1.8"
          stroke-linecap="round"
          aria-hidden="true"
        >
          <path d="M8 3.5v9M3.5 8h9" />
        </svg>
      </button>
    </form>

    <p v-if="storageBlocked" class="hint">本地存储不可用，本次编辑不会保存</p>
  </section>
</template>

<style scoped>
.tasks {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-width: 0;
  padding: var(--space-3) var(--space-3) var(--space-3);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  background: var(--bg);
  box-shadow: var(--shadow-xs);
  overflow: hidden;
}

.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
}

.title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  color: var(--fg-muted);
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
}

.icon {
  flex: none;
  width: 14px;
  height: 14px;
  color: var(--accent);
}

.count {
  color: var(--fg-subtle);
  font-family: var(--font-mono);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}

.count.all {
  color: var(--success);
}

.list {
  flex: 1 1 auto;
  min-height: 0;
  margin: 0;
  padding: 0;
  overflow-y: auto;
  list-style: none;
}

.list::-webkit-scrollbar {
  width: 5px;
}

.list::-webkit-scrollbar-track {
  background: transparent;
}

.list::-webkit-scrollbar-thumb {
  border-radius: var(--radius-pill);
  background: var(--border-strong);
}

.task {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  padding: 2px 0;
  font-size: 12.5px;
  line-height: 1.45;
}

.check {
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 14px;
  height: 14px;
  margin-top: 2px;
  padding: 0;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  background: var(--bg);
  color: var(--accent-fg);
  transition: border-color var(--dur-fast) var(--ease), background-color var(--dur-fast) var(--ease);
}

.check:hover {
  border-color: var(--accent);
}

.check svg {
  width: 11px;
  height: 11px;
}

.task.done .check {
  border-color: var(--success);
  background: var(--success);
}

.text {
  flex: 1 1 auto;
  min-width: 0;
  color: var(--fg);
  overflow-wrap: anywhere;
}

.task.done .text {
  color: var(--fg-subtle);
  text-decoration: line-through;
  text-decoration-color: color-mix(in srgb, var(--fg-subtle) 60%, transparent);
}

.remove {
  flex: none;
  width: 16px;
  height: 16px;
  margin-top: 0;
  padding: 0;
  border: none;
  border-radius: var(--radius-sm);
  background: none;
  color: var(--fg-subtle);
  font-size: 14px;
  line-height: 1;
  opacity: 0;
  transition: opacity var(--dur-fast) var(--ease), color var(--dur-fast) var(--ease);
}

.task:hover .remove,
.remove:focus-visible {
  opacity: 1;
}

.remove:hover {
  color: var(--danger);
}

.empty {
  flex: 1 1 auto;
  display: flex;
  align-items: center;
  margin: 0;
  color: var(--fg-subtle);
  font-size: 12px;
}

.add {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: auto;
  padding-top: var(--space-2);
  border-top: 1px solid var(--border);
}

.input {
  flex: 1 1 auto;
  min-width: 0;
  padding: 2px 0;
  border: none;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--fg);
  font-size: 12.5px;
}

.input::placeholder {
  color: var(--fg-subtle);
}

.input:focus {
  outline: none;
}

.input:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}

.submit {
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  padding: 0;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--bg-soft);
  color: var(--accent);
  transition: border-color var(--dur-fast) var(--ease), background-color var(--dur-fast) var(--ease),
    color var(--dur-fast) var(--ease);
}

.submit svg {
  width: 11px;
  height: 11px;
}

.submit:hover:not(:disabled) {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.submit:disabled {
  color: var(--fg-subtle);
  cursor: not-allowed;
  opacity: 0.6;
}

.hint {
  margin: 0;
  color: var(--warning);
  font-size: 11px;
}

/* 中等宽度（1240–1859px）下左栏改为单列堆叠，待办卡不再被拉伸到整列高，
   列表若不限高会撑到数百像素、把左栏顶出视口，这里限制为 4 行左右 */
@media (min-width: 1240px) and (max-width: 1859px) {
  .list {
    max-height: 176px;
  }
}

@media (max-width: 640px) {
  .list {
    max-height: 200px;
  }
}
</style>
