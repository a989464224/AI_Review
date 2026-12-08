import { ref } from 'vue'
import { defineStore } from 'pinia'
import { chatApi } from '../api/chat'
import type { ChatMessage, ChatSession } from '../types/chat'

/** 普通聊天 store：只保存会话与消息，不持有任何资料范围字段。 */
export const useChatStore = defineStore('chat', () => {
  const current = ref<ChatSession | null>(null)
  const messages = ref<ChatMessage[]>([])
  const loading = ref(false)
  const asking = ref(false)
  const error = ref('')

  async function loadSession(id: number): Promise<void> {
    loading.value = true
    error.value = ''
    try {
      const page = await chatApi.messages(id)
      messages.value = page.messages
    } catch (caught) {
      error.value = caught instanceof Error ? caught.message : '会话加载失败'
      throw caught
    } finally {
      loading.value = false
    }
  }

  async function ask(question: string): Promise<void> {
    const text = question.trim()
    if (text === '') throw new Error('请输入问题')
    if (current.value === null) throw new Error('会话尚未创建')

    asking.value = true
    error.value = ''
    try {
      const result = await chatApi.askChat(current.value.id, { question: text })
      messages.value = [...messages.value, result.userMessage, result.assistantMessage]
    } catch (caught) {
      error.value = caught instanceof Error ? caught.message : '聊天失败'
      throw caught
    } finally {
      asking.value = false
    }
  }

  function reset(): void {
    current.value = null
    messages.value = []
    loading.value = false
    asking.value = false
    error.value = ''
  }

  return {
    current,
    messages,
    loading,
    asking,
    error,
    loadSession,
    ask,
    reset,
  }
})
