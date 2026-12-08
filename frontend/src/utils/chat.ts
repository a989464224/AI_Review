import type { SelectedScope } from '../types/chat'

/** 空范围不得发起 RAG 请求；知识库 ID 与资料列表二选一。 */
export function isScopeEmpty(scope: SelectedScope | null | undefined): boolean {
  if (scope === null || scope === undefined) return true
  const hasKnowledgeBase = typeof scope.knowledgeBaseId === 'number' && scope.knowledgeBaseId > 0
  const hasResources = Array.isArray(scope.resourceIds) && scope.resourceIds.length > 0
  return !hasKnowledgeBase && !hasResources
}
