<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Composer from '../components/chat/Composer.vue'
import MessageBubble from '../components/chat/MessageBubble.vue'
import { useChatStore } from '../stores/chat'
import { useChatSessionsStore } from '../stores/chatSessions'

const route = useRoute()
const router = useRouter()
const sessions = useChatSessionsStore()
const chat = useChatStore()
const askError = ref('')

function parseId(value: unknown): number | null {
  const raw = Array.isArray(value) ? value[0] : value
  const id = Number(raw)
  return Number.isInteger(id) && id > 0 ? id : null
}

async function init(): Promise<void> {
  askError.value = ''
  const id = parseId(route.params.id)
  if (id === null) {
    try {
      const session = await sessions.create('chat')
      await router.replace({ name: 'chat-session', params: { id: String(session.id) } })
    } catch (caught) {
      askError.value = caught instanceof Error ? caught.message : '新建会话失败'
    }
    return
  }

  chat.current = {
    id,
    mode: 'chat',
    title: '',
    createdAt: '',
    updatedAt: '',
  }
  try {
    await chat.loadSession(id)
  } catch (caught) {
    askError.value = caught instanceof Error ? caught.message : '会话加载失败'
  }
}

async function ask(question: string): Promise<void> {
  askError.value = ''
  try {
    await chat.ask(question)
  } catch (caught) {
    askError.value = caught instanceof Error ? caught.message : '聊天失败'
  }
}

onMounted(init)
watch(() => route.params.id, init)
</script>

<template>
  <section class="page">
    <header class="head">
      <div>
        <h1>普通聊天</h1>
        <p class="muted">不检索你的笔记或文件，也不展示资料引用。</p>
      </div>
      <RouterLink class="btn" :to="{ name: 'chats' }">返回会话列表</RouterLink>
    </header>

    <p v-if="askError !== ''" class="form-error">{{ askError }}</p>
    <p v-if="chat.loading" class="muted">加载中…</p>

    <div class="messages">
      <p v-if="!chat.loading && chat.messages.length === 0" class="muted empty">输入问题开始聊天。</p>
      <MessageBubble v-for="message in chat.messages" :key="message.id" :message="message" />
    </div>

    <Composer :disabled="chat.asking" @submit="ask" />
  </section>
</template>

<style scoped>
.page {
  max-width: 900px;
  margin: 0 auto;
}
.head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}
h1 {
  margin: 0 0 4px;
  font-size: 22px;
}
.muted {
  margin: 0;
  color: var(--fg-muted);
  font-size: 13px;
}
.messages {
  margin: 18px 0;
  min-height: 200px;
}
.empty {
  padding: 40px 0;
  text-align: center;
}
</style>
