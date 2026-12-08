import { ref } from 'vue'
import { defineStore } from 'pinia'
import { chatApi } from '../api/chat'
import type { ChatMessage, ChatSession, SelectedScope } from '../types/chat'
import { isScopeEmpty } from '../utils/chat'

export const useRagSessionStore = defineStore('ragSession', () => {
  const current = ref<ChatSession | null>(null)
  const messages = ref<ChatMessage[]>([])
  const scope = ref<SelectedScope>({})
  const loading = ref(false)
  const asking = ref(false)
  const error = ref('')

  function setScope(next: SelectedScope): void {
    scope.value = next
  }

  async function loadSession(id: number): Promise<void> {
    loading.value = true
    error.value = ''
    try {
      const page = await chatApi.messages(id)
      messages.value = page.messages
      scope.value = page.selectedScope ?? {}
    } catch (caught) {
      error.value = caught instanceof Error ? caught.message : '会话加载失败'
      throw caught
    } finally {
      loading.value = false
    }
  }

  /** 每轮都显式提交当前范围；范围为空时不发请求，避免无依据检索。 */
  async function ask(question: string): Promise<void> {
    const text = question.trim()
    if (text === '') throw new Error('请输入问题')
    if (isScopeEmpty(scope.value)) throw new Error('请选择知识库或资料')
    if (current.value === null) throw new Error('会话尚未创建')

    asking.value = true
    error.value = ''
    try {
      const result = await chatApi.askRag(current.value.id, {
        question: text,
        selectedScope: scope.value,
      })
      messages.value = [...messages.value, result.userMessage, result.assistantMessage]
    } catch (caught) {
      error.value = caught instanceof Error ? caught.message : '问答失败'
      throw caught
    } finally {
      asking.value = false
    }
  }

  function reset(): void {
    current.value = null
    messages.value = []
    scope.value = {}
    loading.value = false
    asking.value = false
    error.value = ''
  }

  return {
    current,
    messages,
    scope,
    loading,
    asking,
    error,
    setScope,
    loadSession,
    ask,
    reset,
  }
})
