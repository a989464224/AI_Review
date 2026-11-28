import { describe, expect, it } from 'vitest'
import { buildLogQuery, logLevelClass } from './logs'

describe('logLevelClass', () => {
  it('maps INFO / WARN / ERROR to their style classes', () => {
    expect(logLevelClass('INFO')).toBe('log-level--info')
    expect(logLevelClass('WARN')).toBe('log-level--warn')
    expect(logLevelClass('ERROR')).toBe('log-level--error')
  })

  it('is case-insensitive', () => {
    expect(logLevelClass('info')).toBe('log-level--info')
    expect(logLevelClass('error')).toBe('log-level--error')
  })

  it('falls back to info style for unknown levels', () => {
    expect(logLevelClass('DEBUG')).toBe('log-level--info')
  })
})

describe('buildLogQuery', () => {
  it('builds a query string with all filters', () => {
    expect(buildLogQuery({ page: 2, size: 50, level: 'ERROR', keyword: 'hello', traceId: 'abc' }))
      .toBe('?page=2&size=50&level=ERROR&keyword=hello&traceId=abc')
  })

  it('omits empty values and the ALL level', () => {
    expect(buildLogQuery({ level: 'ALL', keyword: '  ', traceId: '' })).toBe('')
  })
})
