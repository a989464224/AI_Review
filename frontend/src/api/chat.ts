import { del, patch, post, request } from './request'
import type {
  AskMessagePayload,
  AskRagPayload,
  AskResult,
  ChatMessagePage,
  ChatSession,
  SelectedScope,
} from '../types/chat'

export const chatApi = {
  /** 会话列表；keyword 非空时服务端按标题或消息正文过滤。 */
  list: (keyword?: string) =>
    request<ChatSession[]>(
      keyword === undefined || keyword.trim() === ''
        ? '/api/chat/sessions'
        : `/api/chat/sessions?keyword=${encodeURIComponent(keyword.trim())}`,
    ),
  create: () => post<ChatSession>('/api/chat/sessions', {}),
  /** 改名和/或更新范围；字段为 undefined 时不改动。 */
  update: (id: number, payload: { title?: string; selectedScope?: SelectedScope }) =>
    patch<ChatSession>(`/api/chat/sessions/${id}`, payload),
  remove: (id: number) => del<null>(`/api/chat/sessions/${id}`),
  messages: (id: number) => request<ChatMessagePage>(`/api/chat/sessions/${id}/messages`),
  /** 统一提问：带 selectedScope 走 RAG，不带则普通聊天。 */
  ask: (id: number, payload: AskMessagePayload) =>
    post<AskResult>(`/api/chat/sessions/${id}/messages`, payload),
  /** 兼容旧客户端。 */
  askRag: (id: number, payload: AskRagPayload) =>
    post<AskResult>(`/api/rag/sessions/${id}/messages`, payload),
}
