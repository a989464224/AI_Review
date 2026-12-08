import { describe, expect, it } from 'vitest'
import { isScopeEmpty } from './chat'

describe('isScopeEmpty', () => {
  it('treats null, undefined and empty object as empty', () => {
    expect(isScopeEmpty(null)).toBe(true)
    expect(isScopeEmpty(undefined)).toBe(true)
    expect(isScopeEmpty({})).toBe(true)
    expect(isScopeEmpty({ resourceIds: [] })).toBe(true)
  })

  it('accepts a knowledge base id', () => {
    expect(isScopeEmpty({ knowledgeBaseId: 5 })).toBe(false)
    expect(isScopeEmpty({ knowledgeBaseId: 0 })).toBe(true)
  })

  it('accepts at least one resource', () => {
    expect(isScopeEmpty({ resourceIds: [{ resourceType: 'NOTE', resourceId: 1 }] })).toBe(false)
  })
})
