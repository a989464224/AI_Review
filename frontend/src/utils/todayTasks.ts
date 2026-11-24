/** 单条待办：id 用于列表 key，text 已去空白，done 表示是否勾选完成。 */
export interface TodoTask {
  id: string
  text: string
  done: boolean
}

export const TASK_TEXT_MAX = 120

const pad = (value: number): string => String(value).padStart(2, '0')

/** 本地自然日 key（YYYY-MM-DD），待办按此分区，跨天自动作废。 */
export function dayKey(date: Date = new Date()): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

function sanitizeTask(value: unknown): TodoTask | null {
  if (typeof value !== 'object' || value === null) return null
  const raw = value as Record<string, unknown>
  if (typeof raw.id !== 'string' || raw.id === '') return null
  if (typeof raw.text !== 'string') return null
  const text = raw.text.trim().slice(0, TASK_TEXT_MAX)
  if (text === '') return null
  return { id: raw.id, text, done: raw.done === true }
}

/**
 * 从本地存储字符串还原待办。
 * 只接受 date 与今天一致的快照，格式异常、缺字段、重复 id 的条目一律丢弃。
 */
export function parseTasks(raw: string | null | undefined, today: string): TodoTask[] {
  if (typeof raw !== 'string' || raw === '') return []

  let parsed: unknown
  try {
    parsed = JSON.parse(raw)
  } catch {
    return []
  }
  if (typeof parsed !== 'object' || parsed === null) return []

  const store = parsed as Record<string, unknown>
  if (store.date !== today || !Array.isArray(store.tasks)) return []

  const tasks: TodoTask[] = []
  const seen = new Set<string>()
  for (const item of store.tasks) {
    const task = sanitizeTask(item)
    if (task === null || seen.has(task.id)) continue
    seen.add(task.id)
    tasks.push(task)
  }
  return tasks
}

/** 写回本地存储的载荷；写失败由调用方决定降级策略。 */
export function serializeTasks(tasks: readonly TodoTask[], today: string): string {
  return JSON.stringify({ date: today, tasks })
}

/** 完成进度，供标题右侧计数使用。 */
export function taskStats(tasks: readonly TodoTask[]): { done: number; total: number } {
  let done = 0
  for (const task of tasks) if (task.done) done += 1
  return { done, total: tasks.length }
}

/** 追加一条待办；空文本直接被忽略，避免回车误触产生空行。 */
export function appendTask(tasks: readonly TodoTask[], text: string, id: string): TodoTask[] {
  const clean = text.trim().slice(0, TASK_TEXT_MAX)
  if (clean === '') return tasks.slice()
  return [...tasks, { id, text: clean, done: false }]
}
