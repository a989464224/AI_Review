import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { chatApi } from '../api/chat'
import type { ChatMode, ChatSession } from '../types/chat'

export const useChatSessionsStore = defineStore('chatSessions', () => {
  const sessions = ref<ChatSession[]>([])
  const loading = ref(false)
  const error = ref('')

  const ragSessions = computed(() => sessions.value.filter((session) => session.mode === 'rag'))
  const chatSessions = computed(() => sessions.value.filter((session) => session.mode === 'chat'))

  async function fetchList(mode?: ChatMode): Promise<void> {
    loading.value = true
    error.value = ''
    try {
      sessions.value = await chatApi.list(mode)
    } catch (caught) {
      error.value = caught instanceof Error ? caught.message : '会话加载失败'
      throw caught
    } finally {
      loading.value = false
    }
  }

  async function create(mode: ChatMode, title?: string): Promise<ChatSession> {
    error.value = ''
    try {
      const session = await chatApi.create(mode, title)
      sessions.value = [session, ...sessions.value.filter((item) => item.id !== session.id)]
      return session
    } catch (caught) {
      error.value = caught instanceof Error ? caught.message : '新建会话失败'
      throw caught
    }
  }

  async function remove(id: number): Promise<void> {
    error.value = ''
    try {
      await chatApi.remove(id)
      sessions.value = sessions.value.filter((session) => session.id !== id)
    } catch (caught) {
      error.value = caught instanceof Error ? caught.message : '删除会话失败'
      throw caught
    }
  }

  function reset(): void {
    sessions.value = []
    loading.value = false
    error.value = ''
  }

  return {
    sessions,
    loading,
    error,
    ragSessions,
    chatSessions,
    fetchList,
    create,
    remove,
    reset,
  }
})
