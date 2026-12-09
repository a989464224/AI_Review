import { describe, expect, it } from 'vitest'
import { ref, toRaw } from 'vue'
import { isScopeEmpty, mergeScopeIntoPicker, pickerStateFromScope } from './chat'
import type { SelectedScope } from '../types/chat'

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

describe('pickerStateFromScope', () => {
  it('restores whole-knowledge-base selection when switching sessions', () => {
    expect(pickerStateFromScope({ knowledgeBaseId: 3 })).toEqual({
      mode: 'kb',
      knowledgeBaseId: 3,
      resources: [],
    })
  })

  it('keeps selected knowledge base for resource scope so its list can be loaded', () => {
    const resources = [{ resourceType: 'NOTE' as const, resourceId: 7 }]
    expect(pickerStateFromScope({ resourceIds: resources }, 2)).toEqual({
      mode: 'resources',
      knowledgeBaseId: 2,
      resources,
    })
  })

  it('clears stale selection for an empty scope on a newly switched session', () => {
    expect(pickerStateFromScope({}, 5)).toEqual({
      mode: 'resources',
      knowledgeBaseId: null,
      resources: [],
    })
  })

  it('handles null scope', () => {
    expect(pickerStateFromScope(null)).toEqual({
      mode: 'resources',
      knowledgeBaseId: null,
      resources: [],
    })
  })
})

describe('mergeScopeIntoPicker', () => {
  const current = {
    mode: 'resources' as const,
    knowledgeBaseId: 4,
    resources: [] as { resourceType: 'NOTE' | 'DOCUMENT'; resourceId: number }[],
  }

  it('keeps the selected knowledge base for an empty scope emitted while choosing resources', () => {
    // 指定资料模式下刚选知识库、或取消最后一个勾选时会发出空范围，
    // 此时知识库下拉只是资料列表的筛选器，不能被清空。
    expect(mergeScopeIntoPicker({}, current)).toEqual({
      mode: 'resources',
      knowledgeBaseId: 4,
      resources: [],
    })
  })

  it('syncs an explicit knowledge-base scope', () => {
    expect(mergeScopeIntoPicker({ knowledgeBaseId: 9 }, current)).toEqual({
      mode: 'kb',
      knowledgeBaseId: 9,
      resources: [],
    })
  })

  it('syncs resource ids while preserving the knowledge base used to list them', () => {
    const resources = [{ resourceType: 'NOTE' as const, resourceId: 12 }]
    expect(mergeScopeIntoPicker({ resourceIds: resources }, current)).toEqual({
      mode: 'resources',
      knowledgeBaseId: 4,
      resources,
    })
  })

  it('recognizes a self-emitted scope echo through the reactive proxy', () => {
    // 父组件把 emit 的对象存进 ref 后会变成 reactive 代理，直接引用比较恒为 false，
    // 必须用 toRaw 还原才能识别「自身回显」，否则选库会被当成会话切换而清空。
    const emitted: SelectedScope = {}
    const scopeRef = ref<SelectedScope>({})
    scopeRef.value = emitted
    expect(scopeRef.value === emitted).toBe(false)
    expect(toRaw(scopeRef.value) === emitted).toBe(true)
  })
})
