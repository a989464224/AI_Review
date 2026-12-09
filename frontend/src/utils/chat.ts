import type { ScopedResource, SelectedScope } from '../types/chat'

/** 空范围不得发起 RAG 请求；知识库 ID 与资料列表二选一。 */
export function isScopeEmpty(scope: SelectedScope | null | undefined): boolean {
  if (scope === null || scope === undefined) return true
  const hasKnowledgeBase = typeof scope.knowledgeBaseId === 'number' && scope.knowledgeBaseId > 0
  const hasResources = Array.isArray(scope.resourceIds) && scope.resourceIds.length > 0
  return !hasKnowledgeBase && !hasResources
}

export type PickerMode = 'kb' | 'resources'

export type PickerState = {
  mode: PickerMode
  knowledgeBaseId: number | null
  resources: ScopedResource[]
}

/**
 * 由 store 中的范围派生范围选择器的显示状态。
 * 切换会话时必须用它重建选择器状态，否则界面会残留上一个会话的"已选知识库"，
 * 让用户误以为当前会话已选范围，实际提问却走普通聊天。
 */
export function pickerStateFromScope(
  scope: SelectedScope | null | undefined,
  currentKnowledgeBaseId?: number | null,
): PickerState {
  const kbId = scope?.knowledgeBaseId
  if (typeof kbId === 'number' && kbId > 0) {
    return { mode: 'kb', knowledgeBaseId: kbId, resources: [] }
  }
  if (Array.isArray(scope?.resourceIds) && scope.resourceIds.length > 0) {
    return {
      mode: 'resources',
      knowledgeBaseId: currentKnowledgeBaseId ?? null,
      resources: [...scope.resourceIds],
    }
  }
  // 空范围：清空一切选择，避免上一个会话的选中态残留
  return { mode: 'resources', knowledgeBaseId: null, resources: [] }
}

/**
 * 当前会话内范围变化时的状态同步（与会话切换的硬重置不同）。
 *
 * 「资料所属知识库」只是用来展示资料列表的 UI 状态，并不包含在 SelectedScope 里，
 * 因此空范围（如指定资料模式下刚选库、或取消最后一个勾选）不能把它清掉，否则
 * 下拉会弹回「请选择」、资料列表消失。会话切换由组件 key 重建走 pickerStateFromScope 硬重置。
 */
export function mergeScopeIntoPicker(
  scope: SelectedScope | null | undefined,
  current: PickerState,
): PickerState {
  const kbId = scope?.knowledgeBaseId
  if (typeof kbId === 'number' && kbId > 0) {
    return { mode: 'kb', knowledgeBaseId: kbId, resources: [] }
  }
  if (Array.isArray(scope?.resourceIds) && scope.resourceIds.length > 0) {
    return {
      mode: 'resources',
      knowledgeBaseId: current.knowledgeBaseId,
      resources: [...scope.resourceIds],
    }
  }
  return { mode: current.mode, knowledgeBaseId: current.knowledgeBaseId, resources: [] }
}
