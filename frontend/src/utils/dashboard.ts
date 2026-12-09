/** 大屏格式化工具：数字统一量级，避免 1200000 这种宽度失控的写法。 */

const UNIT_WAN = 10_000
const UNIT_YI = 100_000_000

/** Token 数：1.2 万 / 3.4 亿；1 万以下保留原值 + 千分位。 */
export function formatTokens(value: number): string {
  if (value >= UNIT_YI) return `${(value / UNIT_YI).toFixed(2)} 亿`
  if (value >= UNIT_WAN) return `${(value / UNIT_WAN).toFixed(1)} 万`
  return Math.round(value).toLocaleString('zh-CN')
}

/** 字节数：KB / MB / GB，保留一位小数。 */
export function formatBytes(value: number): string {
  if (value >= 1024 ** 3) return `${(value / 1024 ** 3).toFixed(2)} GB`
  if (value >= 1024 ** 2) return `${(value / 1024 ** 2).toFixed(1)} MB`
  if (value >= 1024) return `${(value / 1024).toFixed(1)} KB`
  return `${Math.round(value)} B`
}

/** 百分比：最多一位小数，超过 100 截断（额度可以超支，但进度条不溢出）。 */
export function formatPercent(value: number): string {
  return `${Math.min(Math.max(value, 0), 100).toFixed(1)}%`
}

/** HH:mm:ss，用于「最后刷新」时间。 */
export function formatClock(value: Date): string {
  return value.toLocaleTimeString('zh-CN', { hour12: false })
}

/** 最近活跃：今天 / 昨天 / MM-DD。 */
export function formatActiveAt(value: string | null): string {
  if (value === null || value === '') return '—'
  const date = new Date(value.replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return '—'
  const now = new Date()
  const sameDay = date.toDateString() === now.toDateString()
  if (sameDay) return `今天 ${date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })}`
  return `${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')} ${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
}

/** 场景码 -> 中文标签。 */
export function sceneLabel(scene: string): string {
  const map: Record<string, string> = {
    CHAT: '普通聊天',
    RAG: '知识库问答',
    INDEX: '索引嵌入',
    TEST: '连通性测试',
  }
  return map[scene] ?? scene
}
