import { describe, expect, it } from 'vitest'
import {
  TASK_TEXT_MAX,
  appendTask,
  dayKey,
  parseTasks,
  serializeTasks,
  taskStats,
} from './todayTasks'

describe('dayKey', () => {
  it('按本地时间格式化为 YYYY-MM-DD 并补零', () => {
    expect(dayKey(new Date(2026, 10, 24, 8, 5))).toBe('2026-11-24')
    expect(dayKey(new Date(2026, 0, 3, 23, 59))).toBe('2026-01-03')
  })

  it('与 serializeTasks 的快照可以往返', () => {
    const tasks = [{ id: 'a', text: '写周报', done: true }]
    const raw = serializeTasks(tasks, '2026-11-24')
    expect(parseTasks(raw, '2026-11-24')).toEqual(tasks)
  })
})

describe('parseTasks', () => {
  it('读取当天的待办并还原完成态', () => {
    const raw = JSON.stringify({
      date: '2026-11-24',
      tasks: [
        { id: 'a', text: '  写周报  ', done: true },
        { id: 'b', text: '读书', done: false },
      ],
    })
    expect(parseTasks(raw, '2026-11-24')).toEqual([
      { id: 'a', text: '写周报', done: true },
      { id: 'b', text: '读书', done: false },
    ])
  })

  it('丢弃其他日期、损坏 JSON 与非法结构', () => {
    expect(parseTasks(JSON.stringify({ date: '2026-11-23', tasks: [] }), '2026-11-24')).toEqual([])
    expect(parseTasks('{oops', '2026-11-24')).toEqual([])
    expect(parseTasks('[]', '2026-11-24')).toEqual([])
    expect(parseTasks(null, '2026-11-24')).toEqual([])
    expect(parseTasks(undefined, '2026-11-24')).toEqual([])
  })

  it('跳过空文本、缺字段与重复 id，并截断超长文本', () => {
    const raw = JSON.stringify({
      date: '2026-11-24',
      tasks: [
        { id: 'a', text: '   ', done: false },
        { text: '缺 id', done: false },
        { id: 'b', text: '有效', done: 'yes' },
        { id: 'b', text: '重复 id', done: false },
        { id: 'c', text: 'x'.repeat(TASK_TEXT_MAX + 20), done: false },
      ],
    })
    const tasks = parseTasks(raw, '2026-11-24')
    expect(tasks.map((task) => task.id)).toEqual(['b', 'c'])
    expect(tasks[0]?.done).toBe(false)
    expect(tasks[1]?.text).toHaveLength(TASK_TEXT_MAX)
  })
})

describe('appendTask', () => {
  it('追加去空白后的新事项', () => {
    const next = appendTask([], '  写周报  ', 'id-1')
    expect(next).toEqual([{ id: 'id-1', text: '写周报', done: false }])
  })

  it('空文本不新增，且不改动原有数组', () => {
    const current = [{ id: 'a', text: '原有', done: false }]
    const next = appendTask(current, '   ', 'id-2')
    expect(next).toEqual(current)
    expect(next).not.toBe(current)
    expect(current).toHaveLength(1)
  })
})

describe('taskStats', () => {
  it('统计完成数与总数', () => {
    expect(taskStats([])).toEqual({ done: 0, total: 0 })
    expect(
      taskStats([
        { id: 'a', text: '1', done: true },
        { id: 'b', text: '2', done: false },
        { id: 'c', text: '3', done: true },
      ]),
    ).toEqual({ done: 2, total: 3 })
  })
})
