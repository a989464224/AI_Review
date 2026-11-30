import { describe, expect, it } from 'vitest'
import { countNotesByDate, noteDateKey } from './noteCalendar'

describe('noteDateKey', () => {
  it('从本地时间字符串取日期', () => {
    expect(noteDateKey('2026-11-24 08:15:30')).toBe('2026-11-24')
  })

  it('拒绝空值与格式异常的时间', () => {
    expect(noteDateKey(null)).toBeNull()
    expect(noteDateKey(undefined)).toBeNull()
    expect(noteDateKey('')).toBeNull()
    expect(noteDateKey('2026/11/24')).toBeNull()
    expect(noteDateKey('2026-11-24T08:15:30Z')).toBe('2026-11-24')
  })
})

describe('countNotesByDate', () => {
  it('按创建日期累加，并跳过无效时间', () => {
    const counts = countNotesByDate([
      { createdAt: '2026-11-24 09:00:00' },
      { createdAt: '2026-11-24 20:00:00' },
      { createdAt: '2026-11-23 10:00:00' },
      { createdAt: 'bad' },
    ])

    expect(counts.get('2026-11-24')).toBe(2)
    expect(counts.get('2026-11-23')).toBe(1)
    expect(counts.size).toBe(2)
  })

  it('修改时间不参与日历标记', () => {
    const counts = countNotesByDate([
      { createdAt: '2026-11-23 09:00:00', updatedAt: '2026-11-29 10:00:00' },
      { createdAt: '2026-11-24 09:00:00', updatedAt: '2026-11-29 11:00:00' },
    ])

    expect(counts.get('2026-11-23')).toBe(1)
    expect(counts.get('2026-11-24')).toBe(1)
    expect(counts.get('2026-11-29')).toBeUndefined()
    expect(counts.size).toBe(2)
  })

  it('空列表返回空统计', () => {
    expect(countNotesByDate([]).size).toBe(0)
  })
})
