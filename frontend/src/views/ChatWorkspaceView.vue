<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Composer from '../components/chat/Composer.vue'
import MessageBubble from '../components/chat/MessageBubble.vue'
import ScopePicker from '../components/chat/ScopePicker.vue'
import { useChatSessionsStore } from '../stores/chatSessions'
import type { SelectedScope } from '../types/chat'

const route = useRoute()
const router = useRouter()
const store = useChatSessionsStore()

const keyword = ref('')
const pageError = ref('')
const askError = ref('')
const renamingId = ref<number | null>(null)
const renameText = ref('')

function parseId(value: unknown): number | null {
  const raw = Array.isArray(value) ? value[0] : value
  const id = Number(raw)
  return Number.isInteger(id) && id > 0 ? id : null
}

async function loadList(): Promise<void> {
  pageError.value = ''
  try {
    await store.fetchList(keyword.value)
  } catch (caught) {
    pageError.value = caught instanceof Error ? caught.message : '会话加载失败'
  }
}

/** 根据路由同步选中的会话；无 id 时选列表第一个，但不新建会话。 */
async function syncSelection(): Promise<void> {
  const routeId = parseId(route.params.id)
  if (routeId !== null) {
    if (store.currentId !== routeId) await store.select(routeId)
  } else if (store.sessions.length > 0) {
    await router.replace({ name: 'chats', params: { id: String(store.sessions[0].id) } })
    return
  } else {
    await store.select(null)
    return
  }

  // 知识库详情页「开始问答」带 knowledgeBaseId 进入：空会话预设范围
  const kbId = parseId(route.query.knowledgeBaseId)
  if (kbId !== null && store.messages.length === 0) {
    const next: SelectedScope = { knowledgeBaseId: kbId }
    await onScopeChange(next)
    await router.replace({ name: 'chats', params: { id: String(store.currentId) } })
  }
}

onMounted(async () => {
  await loadList()
  await syncSelection()
})

watch(() => route.params.id, () => {
  void syncSelection()
})

watch(keyword, () => {
  void loadList()
})

async function createSession(): Promise<void> {
  pageError.value = ''
  try {
    const session = await store.create()
    keyword.value = ''
    await loadList()
    await router.push({ name: 'chats', params: { id: String(session.id) } })
    await store.select(session.id)
  } catch (caught) {
    pageError.value = caught instanceof Error ? caught.message : '新建会话失败'
  }
}

async function removeSession(id: number): Promise<void> {
  if (!window.confirm('确定删除这个会话吗？此操作不可撤销。')) return
  pageError.value = ''
  try {
    const wasCurrent = store.currentId === id
    await store.remove(id)
    if (wasCurrent) {
      const next = store.sessions[0]
      await router.replace(
        next === undefined
          ? { name: 'chats' }
          : { name: 'chats', params: { id: String(next.id) } },
      )
      await store.select(next?.id ?? null)
    }
  } catch (caught) {
    pageError.value = caught instanceof Error ? caught.message : '删除会话失败'
  }
}

function startRename(id: number, title: string): void {
  renamingId.value = id
  renameText.value = title
}

async function commitRename(): Promise<void> {
  const id = renamingId.value
  renamingId.value = null
  const title = renameText.value.trim()
  if (id === null || title === '') return
  try {
    await store.rename(id, title)
  } catch (caught) {
    pageError.value = caught instanceof Error ? caught.message : '重命名失败'
  }
}

function cancelRename(): void {
  renamingId.value = null
  renameText.value = ''
}

async function onScopeChange(next: SelectedScope): Promise<void> {
  askError.value = ''
  try {
    await store.persistScope(next)
  } catch (caught) {
    askError.value = caught instanceof Error ? caught.message : '范围保存失败'
  }
}

async function ask(question: string): Promise<void> {
  askError.value = ''
  try {
    await store.ask(question)
  } catch (caught) {
    askError.value = caught instanceof Error ? caught.message : '提问失败'
  }
}

const hasCurrent = computed(() => store.currentId !== null)
</script>

<template>
  <section class="workspace">
    <!-- 左栏：历史会话 -->
    <aside class="sidebar">
      <div class="sidebar__head">
        <h1>问答</h1>
        <button class="btn btn-primary" type="button" @click="createSession">新建会话</button>
      </div>
      <input
        v-model="keyword"
        class="search"
        type="search"
        placeholder="搜索会话标题或消息内容"
      />
      <p v-if="pageError !== ''" class="form-error">{{ pageError }}</p>
      <p v-if="store.loading && store.sessions.length === 0" class="muted">加载中…</p>
      <p v-else-if="store.sessions.length === 0" class="muted sidebar__empty">
        {{ keyword === '' ? '还没有会话，点「新建会话」开始。' : '没有匹配的会话。' }}
      </p>
      <ul v-else class="session-list">
        <li
          v-for="session in store.sessions"
          :key="session.id"
          class="session"
          :class="{ 'session--active': session.id === store.currentId }"
        >
          <template v-if="renamingId === session.id">
            <input
              v-model="renameText"
              class="rename"
              type="text"
              maxlength="60"
              @keydown.enter.prevent="commitRename"
              @keydown.esc.prevent="cancelRename"
              @blur="commitRename"
            />
          </template>
          <template v-else>
            <RouterLink
              class="session__link"
              :to="{ name: 'chats', params: { id: String(session.id) } }"
            >
              <span class="session__title">{{ session.title || `会话 ${session.id}` }}</span>
              <time class="session__time">{{ session.updatedAt }}</time>
            </RouterLink>
            <span class="session__actions">
              <button
                class="icon-btn"
                type="button"
                title="重命名"
                @click="startRename(session.id, session.title)"
              >✎</button>
              <button
                class="icon-btn"
                type="button"
                title="删除"
                @click="removeSession(session.id)"
              >✕</button>
            </span>
          </template>
        </li>
      </ul>
    </aside>

    <!-- 右栏：对话区 -->
    <section class="chat">
      <template v-if="hasCurrent">
        <header class="chat__head">
          <div>
            <h2>{{ store.current?.title || '新会话' }}</h2>
            <p class="muted">选择范围即基于知识库问答，不选则直接聊天。</p>
          </div>
        </header>

        <ScopePicker :model-value="store.scope" @update:model-value="onScopeChange" />

        <p v-if="askError !== ''" class="form-error">{{ askError }}</p>
        <p v-if="store.loading" class="muted">加载中…</p>

        <div class="messages">
          <p v-if="!store.loading && store.messages.length === 0" class="muted empty">
            输入问题开始聊天；需要基于资料回答时，先在上方选择范围。
          </p>
          <MessageBubble
            v-for="message in store.messages"
            :key="message.id"
            :message="message"
          />
        </div>

        <Composer :disabled="store.asking" @submit="ask" />
      </template>
      <div v-else class="chat__placeholder">
        <p class="muted">从左侧选择一个会话，或新建一个开始问答。</p>
      </div>
    </section>
  </section>
</template>

<style scoped>
.workspace {
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  gap: 0;
  height: calc(100vh - 96px);
  min-height: 520px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  overflow: hidden;
  background: var(--bg);
}
.sidebar {
  display: flex;
  flex-direction: column;
  min-width: 0;
  border-right: 1px solid var(--border);
  background: var(--bg-soft);
}
.sidebar__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 14px;
}
.sidebar__head h1 {
  margin: 0;
  font-size: 18px;
}
.search {
  margin: 0 14px 10px;
  padding: 8px 10px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg);
  color: var(--fg);
  font-family: inherit;
  font-size: 13px;
}
.session-list {
  list-style: none;
  margin: 0;
  padding: 0 8px 12px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.session {
  display: flex;
  align-items: center;
  border-radius: var(--radius);
  padding: 2px 4px;
}
.session--active {
  background: var(--accent-soft);
}
.session__link {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 8px 8px;
  color: var(--fg);
  text-decoration: none;
}
.session__title {
  font-size: 14px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.session__time {
  font-size: 11px;
  color: var(--fg-subtle);
}
.session__actions {
  display: flex;
  gap: 2px;
  opacity: 0;
}
.session:hover .session__actions {
  opacity: 1;
}
.icon-btn {
  border: none;
  background: transparent;
  color: var(--fg-muted);
  cursor: pointer;
  padding: 4px 6px;
  border-radius: var(--radius-sm);
  font-size: 13px;
}
.icon-btn:hover {
  background: var(--bg);
  color: var(--fg);
}
.rename {
  width: 100%;
  margin: 4px 0;
  padding: 6px 8px;
  border: 1px solid var(--accent);
  border-radius: var(--radius);
  background: var(--bg);
  color: var(--fg);
  font-family: inherit;
  font-size: 14px;
}
.muted {
  color: var(--fg-muted);
  font-size: 12px;
}
.sidebar__empty {
  padding: 24px 14px;
  text-align: center;
}
.chat {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: 16px 20px;
  overflow: hidden;
}
.chat__head h2 {
  margin: 0 0 4px;
  font-size: 18px;
}
.chat__head .muted {
  margin: 0;
}
.chat__placeholder {
  display: grid;
  place-items: center;
  flex: 1;
}
.messages {
  flex: 1;
  overflow-y: auto;
  margin: 14px 0;
  padding-right: 4px;
  min-height: 0;
}
.empty {
  padding: 40px 0;
  text-align: center;
}
</style>
