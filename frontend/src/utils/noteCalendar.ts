/** 从后端下发的本地时间字符串中取出 YYYY-MM-DD；无效值返回 null。 */
export function noteDateKey(value: string | null | undefined): string | null {
  if (typeof value !== 'string' || value.length < 10) return null
  const key = value.slice(0, 10)
  return /^\d{4}-\d{2}-\d{2}$/.test(key) ? key : null
}

/** 按创建日期统计笔记数量，供日历标记与日期筛选使用。 */
export function countNotesByDate<T extends { createdAt: string }>(notes: readonly T[]): Map<string, number> {
  const counts = new Map<string, number>()
  for (const note of notes) {
    const key = noteDateKey(note.createdAt)
    if (key === null) continue
    counts.set(key, (counts.get(key) ?? 0) + 1)
  }
  return counts
}
