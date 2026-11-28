import type { LogLevelFilter } from '../types/admin'

/** 级别对应的展示样式类：INFO 普通色、WARN 黄、ERROR 红。 */
export function logLevelClass(level: string): string {
  switch (level.toUpperCase()) {
    case 'WARN': return 'log-level--warn'
    case 'ERROR': return 'log-level--error'
    default: return 'log-level--info'
  }
}

export interface LogQueryParams {
  page?: number
  size?: number
  level?: LogLevelFilter | string
  keyword?: string
  traceId?: string
}

/** 把日志查询条件拼成查询串；空值不参与，避免向接口传无意义的参数。 */
export function buildLogQuery(params: LogQueryParams): string {
  const query = new URLSearchParams()
  if (params.page !== undefined) query.set('page', String(params.page))
  if (params.size !== undefined) query.set('size', String(params.size))
  if (params.level && params.level !== 'ALL') query.set('level', params.level)
  if (params.keyword && params.keyword.trim() !== '') query.set('keyword', params.keyword.trim())
  if (params.traceId && params.traceId.trim() !== '') query.set('traceId', params.traceId.trim())
  const qs = query.toString()
  return qs === '' ? '' : `?${qs}`
}
