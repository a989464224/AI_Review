import { del, post, request } from './request'
import type {
  AskChatPayload,
  AskRagPayload,
  AskResult,
  ChatMessagePage,
  ChatMode,
  ChatSession,
} from '../types/chat'

function sessionPath(mode?: ChatMode): string {
  return mode === undefined ? '/api/chat/sessions' : `/api/chat/sessions?mode=${mode}`
}

export const chatApi = {
  /** 会话列表；按 mode 过滤时由服务端返回，不在前端伪造筛选。 */
  list: (mode?: ChatMode) => request<ChatSession[]>(sessionPath(mode)),
  create: (mode: ChatMode, title?: string) => post<ChatSession>('/api/chat/sessions', { mode, title }),
  remove: (id: number) => del<null>(`/api/chat/sessions/${id}`),
  messages: (id: number) => request<ChatMessagePage>(`/api/chat/sessions/${id}/messages`),
  /** 普通聊天：请求体只有 question，绝不携带资料范围。 */
  askChat: (id: number, payload: AskChatPayload) =>
    post<AskResult>(`/api/chat/sessions/${id}/messages`, payload),
  /** 知识库问答：请求体携带本次显式授权的资料范围。 */
  askRag: (id: number, payload: AskRagPayload) =>
    post<AskResult>(`/api/rag/sessions/${id}/messages`, payload),
}
