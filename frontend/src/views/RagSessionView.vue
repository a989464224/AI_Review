<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Composer from '../components/chat/Composer.vue'
import MessageBubble from '../components/chat/MessageBubble.vue'
import ScopePicker from '../components/chat/ScopePicker.vue'
import { useChatSessionsStore } from '../stores/chatSessions'
import { useRagSessionStore } from '../stores/ragSession'

const route = useRoute()
const router = useRouter()
const sessions = useChatSessionsStore()
const rag = useRagSessionStore()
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
      const session = await sessions.create('rag')
      await router.replace({ name: 'rag-session', params: { id: String(session.id) }, query: route.query })
    } catch (caught) {
      askError.value = caught instanceof Error ? caught.message : '新建会话失败'
    }
    return
  }

  rag.current = {
    id,
    mode: 'rag',
    title: '',
    createdAt: '',
    updatedAt: '',
  }
  const knowledgeBaseId = parseId(route.query.knowledgeBaseId)
  try {
    await rag.loadSession(id)
    if (rag.messages.length === 0 && knowledgeBaseId !== null) {
      rag.setScope({ knowledgeBaseId })
    }
  } catch (caught) {
    askError.value = caught instanceof Error ? caught.message : '会话加载失败'
  }
}

async function ask(question: string): Promise<void> {
  askError.value = ''
  try {
    await rag.ask(question)
  } catch (caught) {
    askError.value = caught instanceof Error ? caught.message : '问答失败'
  }
}

onMounted(init)
watch(() => route.params.id, init)
</script>

<template>
  <section class="page">
    <header class="head">
      <div>
        <h1>知识库问答</h1>
        <p class="muted">仅在你选定的知识库或资料范围内检索，回答附带引用。</p>
      </div>
      <RouterLink class="btn" :to="{ name: 'chats' }">返回会话列表</RouterLink>
    </header>

    <ScopePicker v-model="rag.scope" />
    <p v-if="askError !== ''" class="form-error">{{ askError }}</p>
    <p v-if="rag.loading" class="muted">加载中…</p>

    <div class="messages">
      <p v-if="!rag.loading && rag.messages.length === 0" class="muted empty">选择范围后，输入第一个问题。</p>
      <MessageBubble v-for="message in rag.messages" :key="message.id" :message="message" />
    </div>

    <Composer :disabled="rag.asking" @submit="ask" />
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
