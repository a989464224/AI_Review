<script setup lang="ts">
import { computed, ref } from 'vue'
import type { NoteSummary } from '../../types/note'
import { countNotesByDate } from '../../utils/noteCalendar'

const props = defineProps<{
  notes: NoteSummary[]
  selected: string | null
}>()

const emit = defineEmits<{
  select: [date: string | null]
}>()

const weekdays = ['日', '一', '二', '三', '四', '五', '六']
const viewDate = ref(new Date())

const pad = (value: number): string => String(value).padStart(2, '0')

const monthTitle = computed(() => `${viewDate.value.getFullYear()}年${viewDate.value.getMonth() + 1}月`)
const counts = computed(() => countNotesByDate(props.notes))

const todayKey = (() => {
  const today = new Date()
  return `${today.getFullYear()}-${pad(today.getMonth() + 1)}-${pad(today.getDate())}`
})()

type Cell = { key: string; day: number; count: number; isToday: boolean }

const cells = computed<(Cell | null)[]>(() => {
  const year = viewDate.value.getFullYear()
  const month = viewDate.value.getMonth()
  const result: (Cell | null)[] = []

  for (let blank = 0; blank < new Date(year, month, 1).getDay(); blank += 1) result.push(null)

  const daysInMonth = new Date(year, month + 1, 0).getDate()
  for (let day = 1; day <= daysInMonth; day += 1) {
    const key = `${year}-${pad(month + 1)}-${pad(day)}`
    result.push({ key, day, count: counts.value.get(key) ?? 0, isToday: key === todayKey })
  }
  return result
})

const selectedCount = computed(() =>
  props.selected === null ? 0 : (counts.value.get(props.selected) ?? 0),
)

function shiftMonth(offset: number): void {
  viewDate.value = new Date(viewDate.value.getFullYear(), viewDate.value.getMonth() + offset, 1)
}

function choose(cell: Cell): void {
  emit('select', props.selected === cell.key ? null : cell.key)
}
</script>

<template>
  <section class="calendar" aria-label="日记日历">
    <header class="month">
      <button class="nav" type="button" aria-label="上个月" @click="shiftMonth(-1)">‹</button>
      <strong>{{ monthTitle }}</strong>
      <button class="nav" type="button" aria-label="下个月" @click="shiftMonth(1)">›</button>
    </header>

    <div class="weekdays" aria-hidden="true">
      <span v-for="day in weekdays" :key="day">{{ day }}</span>
    </div>

    <div class="grid">
      <template v-for="(cell, index) in cells" :key="cell?.key ?? `blank-${index}`">
        <span v-if="cell === null" class="blank" aria-hidden="true"></span>
        <button
          v-else
          class="day"
          :class="{
            'has-note': cell.count > 0,
            'is-today': cell.isToday,
            'is-selected': cell.key === selected,
          }"
          type="button"
          :aria-label="`${cell.key}，${cell.count} 篇笔记`"
          :title="cell.count > 0 ? `${cell.count} 篇笔记` : '这天没有笔记'"
          @click="choose(cell)"
        >
          <span class="num">{{ cell.day }}</span>
          <span v-if="cell.count > 0" class="dot" aria-hidden="true"></span>
        </button>
      </template>
    </div>

    <p class="hint">
      {{ selected === null ? '圆点表示那天创建的笔记，点击日期筛选' : `${selected}：${selectedCount} 篇，再次点击取消` }}
    </p>
  </section>
</template>

<style scoped>
.calendar {
  padding: var(--space-5);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  background: var(--bg);
  box-shadow: var(--shadow-xs);
}

.month {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  margin-bottom: var(--space-3);
  font-size: 14px;
}

.nav {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  padding: 0;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--bg);
  color: var(--fg-muted);
  font-size: 18px;
  line-height: 1;
}

.nav:hover {
  border-color: var(--border-strong);
  background: var(--bg-hover);
  color: var(--fg);
}

.weekdays,
.grid {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 2px;
}

.weekdays {
  margin-bottom: var(--space-1);
  color: var(--fg-subtle);
  font-size: 11px;
  text-align: center;
}

.blank {
  aspect-ratio: 1;
}

.day {
  position: relative;
  display: grid;
  place-items: center;
  aspect-ratio: 1;
  min-width: 0;
  padding: 0;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--fg-muted);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  transition: background-color var(--dur-fast) var(--ease), color var(--dur-fast) var(--ease);
}

.day:hover {
  border-color: var(--border);
  background: var(--bg-hover);
  color: var(--fg);
}

.day.has-note {
  color: var(--fg);
  font-weight: 600;
}

.day.is-today {
  border-color: var(--accent);
}

.day.is-selected {
  border-color: var(--accent);
  background: var(--accent-soft);
  color: var(--accent);
}

.dot {
  position: absolute;
  bottom: 3px;
  width: 4px;
  height: 4px;
  border-radius: var(--radius-pill);
  background: var(--accent);
}

.hint {
  margin: var(--space-3) 0 0;
  padding-top: var(--space-3);
  border-top: 1px solid var(--border);
  color: var(--fg-subtle);
  font-size: 11px;
}
</style>
