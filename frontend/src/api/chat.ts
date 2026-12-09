import { del, patch, post, request } from './request'
import type {
  AskMessagePayload,
  AskRagPayload,
  AskResult,
  ChatMessagePage,
  ChatModelOption,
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
  /** 问答页可选文本模型列表（脱敏）。 */
  models: () => request<ChatModelOption[]>('/api/chat/models'),
  /** 增强提示词：按选定模型改写用户输入。 */
  enhancePrompt: (question: string, modelId?: string | null) =>
    post<{ enhanced: string }>('/api/chat/enhance-prompt', { question, modelId }),
  /** 语音转文字：上传浏览器录音，返回识别出的文本。 */
  transcribe: (audio: Blob, filename: string) => {
    const form = new FormData()
    form.append('file', audio, filename)
    return request<{ text: string }>('/api/chat/transcribe', { method: 'POST', body: form })
  },
}
