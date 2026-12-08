<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useChatSessionsStore } from '../stores/chatSessions'

const store = useChatSessionsStore()
const router = useRouter()
const error = ref('')

async function load(): Promise<void> {
  error.value = ''
  try {
    await store.fetchList()
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : '会话加载失败'
  }
}

async function create(mode: 'rag' | 'chat'): Promise<void> {
  error.value = ''
  try {
    const session = await store.create(mode)
    await router.push({
      name: mode === 'rag' ? 'rag-session' : 'chat-session',
      params: { id: String(session.id) },
    })
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : '新建会话失败'
  }
}

onMounted(load)
</script>

<template>
  <section class="page">
    <header class="head">
      <h1>问答</h1>
      <div class="head-actions">
        <button class="btn" type="button" @click="create('rag')">新建知识库问答</button>
        <button class="btn btn-primary" type="button" @click="create('chat')">新建普通聊天</button>
      </div>
    </header>

    <p v-if="error !== ''" class="form-error">{{ error }}</p>
    <p v-if="store.loading" class="muted">加载中…</p>
    <p v-else-if="store.sessions.length === 0" class="muted empty">还没有会话，点击右上角新建。</p>

    <template v-else>
      <div v-if="store.ragSessions.length > 0" class="group">
        <h2>知识库问答</h2>
        <ul class="list">
          <li v-for="session in store.ragSessions" :key="session.id" class="item">
            <RouterLink :to="{ name: 'rag-session', params: { id: String(session.id) } }">
              {{ session.title || `问答会话 ${session.id}` }}
            </RouterLink>
            <span class="muted">{{ session.updatedAt }}</span>
          </li>
        </ul>
      </div>

      <div v-if="store.chatSessions.length > 0" class="group">
        <h2>普通聊天</h2>
        <ul class="list">
          <li v-for="session in store.chatSessions" :key="session.id" class="item">
            <RouterLink :to="{ name: 'chat-session', params: { id: String(session.id) } }">
              {{ session.title || `聊天会话 ${session.id}` }}
            </RouterLink>
            <span class="muted">{{ session.updatedAt }}</span>
          </li>
        </ul>
      </div>
    </template>
  </section>
</template>

<style scoped>
.page {
  max-width: 900px;
  margin: 0 auto;
}
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
}
.head-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
h1 {
  margin: 0;
  font-size: 22px;
}
h2 {
  font-size: 16px;
  margin: 20px 0 8px;
}
.list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 14px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg);
}
.muted {
  color: var(--fg-muted);
  font-size: 12px;
}
.empty {
  padding: 40px 0;
  text-align: center;
}
</style>
