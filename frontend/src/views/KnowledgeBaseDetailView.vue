<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { documentApi } from '../api/document'
import { knowledgeBaseApi, userDirectoryApi } from '../api/knowledgeBase'
import { noteApi } from '../api/note'
import MarkdownRenderer from '../components/markdown/MarkdownRenderer.vue'
import ResourceItem from '../components/knowledgeBase/ResourceItem.vue'
import { useAuthStore } from '../stores/auth'
import { useKnowledgeBasesStore } from '../stores/knowledgeBases'
import type { KnowledgeBaseCitation, KnowledgeBaseMember, KnowledgeBaseResource } from '../types/knowledgeBase'
import type { DocumentSummary } from '../types/document'
import type { NoteSummary } from '../types/note'
import type { DirectoryUser } from '../types/user'
import { isResourceIncluded, MEMBER_ROLE_LABELS, resourceKey } from '../utils/knowledgeBase'

const props = defineProps<{ id?: string }>()

const store = useKnowledgeBasesStore()
const auth = useAuthStore()
const router = useRouter()

const error = ref('')
const loading = ref(false)
const saving = ref(false)

const pickerOpen = ref(false)
const pickerLoading = ref(false)
const noteCandidates = ref<NoteSummary[]>([])
const documentCandidates = ref<DocumentSummary[]>([])

const kbId = computed(() => {
  if (props.id === undefined) return null
  const parsed = Number(props.id)
  return Number.isInteger(parsed) && parsed > 0 ? parsed : null
})

const invalidId = computed(() => kbId.value === null)
const currentUserId = computed(() => auth.user?.id ?? null)
const roleLabel = computed(() => {
  const role = store.current?.memberRole
  return role ? MEMBER_ROLE_LABELS[role] : '访客'
})

async function load(): Promise<void> {
  if (invalidId.value) {
    error.value = '知识库地址无效'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const id = kbId.value as number
    await Promise.all([store.fetchOne(id), store.fetchMembers(id), store.fetchResources(id)])
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : '知识库加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)

async function onDelete(): Promise<void> {
  if (invalidId.value || store.current === null) return
  if (!window.confirm(`删除知识库「${store.current.name}」？该操作不可撤销。`)) return
  saving.value = true
  error.value = ''
  try {
    await store.remove(kbId.value as number)
    await router.replace({ name: 'knowledge-bases' })
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : '删除失败'
  } finally {
    saving.value = false
  }
}

async function openPicker(): Promise<void> {
  pickerOpen.value = !pickerOpen.value
  if (!pickerOpen.value) return
  if (noteCandidates.value.length === 0 && documentCandidates.value.length === 0) {
    pickerLoading.value = true
    error.value = ''
    try {
      const [notesPage, docsPage] = await Promise.all([noteApi.list({ size: 100 }), documentApi.list(1, 100)])
      noteCandidates.value = notesPage.records
      documentCandidates.value = docsPage.records
    } catch (caught) {
      error.value = caught instanceof Error ? caught.message : '资料加载失败'
      pickerOpen.value = false
    } finally {
      pickerLoading.value = false
    }
  }
}

function included(resourceType: 'NOTE' | 'DOCUMENT', resourceId: number): boolean {
  return isResourceIncluded(store.resources, resourceType, resourceId)
}

async function addCandidate(resourceType: 'NOTE' | 'DOCUMENT', resourceId: number): Promise<void> {
  error.value = ''
  try {
    await store.addResource(kbId.value as number, { resourceType, resourceId })
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : '关联失败'
  }
}

async function onRemoveResource(resource: KnowledgeBaseResource): Promise<void> {
  error.value = ''
  try {
    await store.removeResource(kbId.value as number, resource.resourceType, resource.resourceId)
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : '移除失败'
  }
}

async function onRoleChange(member: KnowledgeBaseMember, event: Event): Promise<void> {
  const value = (event.target as HTMLSelectElement).value
  if (value !== 'EDITOR' && value !== 'VIEWER') return
  error.value = ''
  try {
    await store.changeRole(kbId.value as number, member.userId, value)
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : '角色修改失败'
    try {
      await store.fetchMembers(kbId.value as number)
    } catch {
      // 回滚失败时保留原错误信息
    }
  }
}

async function onRemoveMember(member: KnowledgeBaseMember): Promise<void> {
  const label = member.nickname ?? member.username ?? String(member.userId)
  if (!window.confirm(`移除成员「${label}」？`)) return
  error.value = ''
  try {
    await store.removeMember(kbId.value as number, member.userId)
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : '移除失败'
  }
}

// —— 邀请成员 ——
const inviteOpen = ref(false)
const inviteKeyword = ref('')
const inviteRole = ref<'EDITOR' | 'VIEWER'>('VIEWER')
const inviteResults = ref<DirectoryUser[]>([])
const inviteSearched = ref(false)
const inviteBusy = ref(false)

function toggleInvite(): void {
  inviteOpen.value = !inviteOpen.value
  inviteSearched.value = false
  inviteResults.value = []
}

async function searchUsers(): Promise<void> {
  const keyword = inviteKeyword.value.trim()
  if (keyword === '' || inviteBusy.value) return
  inviteBusy.value = true
  error.value = ''
  try {
    const found = await userDirectoryApi.search(keyword)
    // 已是成员的不再出现在候选列表里
    const memberIds = new Set(store.members.map((member) => member.userId))
    inviteResults.value = found.filter((user) => !memberIds.has(user.id))
    inviteSearched.value = true
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : '用户检索失败'
  } finally {
    inviteBusy.value = false
  }
}

async function inviteUser(user: DirectoryUser): Promise<void> {
  if (invalidId.value || inviteBusy.value) return
  inviteBusy.value = true
  error.value = ''
  try {
    await knowledgeBaseApi.addMember(kbId.value as number, user.id, inviteRole.value)
    await store.fetchMembers(kbId.value as number)
    inviteKeyword.value = ''
    inviteResults.value = []
    inviteSearched.value = false
    inviteOpen.value = false
  } catch (caught) {
    error.value = caught instanceof Error ? caught.message : '邀请失败'
  } finally {
    inviteBusy.value = false
  }
}

// —— 资料预览（点击资料看内容，笔记可直接跳去编辑） ——
type ResourcePreview = {
  resourceType: string
  resourceId: number
  title: string
  content: string
  loading: boolean
}

const preview = ref<ResourcePreview | null>(null)

async function openResource(resource: KnowledgeBaseResource): Promise<void> {
  const base: ResourcePreview = {
    resourceType: resource.resourceType,
    resourceId: resource.resourceId,
    title: resource.name ?? '',
    content: '',
    loading: true,
  }
  preview.value = base
  error.value = ''
  try {
    // 走知识库成员鉴权，VIEWER 也能看到共享库中他人资料的正文
    const content = await knowledgeBaseApi.resourceContent(
      kbId.value as number,
      resource.resourceType,
      resource.resourceId,
    )
    preview.value = {
      ...base,
      title: content.title ?? base.title,
      content: content.content,
      loading: false,
    }
  } catch (caught) {
    preview.value = null
    error.value = caught instanceof Error ? caught.message : '资料内容加载失败'
  }
}

function closePreview(): void {
  preview.value = null
}

/** 笔记跳转到编辑器；文件是上传的附件，没有在线编辑，回文件列表。 */
function editPreview(): void {
  const target = preview.value
  if (target === null) return
  if (target.resourceType === 'NOTE') {
    void router.push({ name: 'note-edit', params: { id: String(target.resourceId) } })
    return
  }
  void router.push({ name: 'documents' })
}

// —— 问答 ——
const question = ref('')
const asking = ref(false)
const askError = ref('')
const answer = ref('')
const citations = ref<KnowledgeBaseCitation[]>([])

async function ask(): Promise<void> {
  if (invalidId.value || asking.value) return
  const q = question.value.trim()
  if (q === '') return
  asking.value = true
  askError.value = ''
  answer.value = ''
  citations.value = []
  try {
    const result = await knowledgeBaseApi.ask(kbId.value as number, q)
    answer.value = result.answer
    citations.value = result.citations
  } catch (caught) {
    askError.value = caught instanceof Error ? caught.message : '提问失败'
  } finally {
    asking.value = false
  }
}
</script>

<template>
  <section class="page">
    <p v-if="error !== ''" class="form-error">{{ error }}</p>
    <p v-if="loading" class="muted">加载中…</p>

    <template v-if="!loading && store.current">
      <header class="head">
        <div class="head-main">
          <h1>{{ store.current.name }}</h1>
          <span class="badge">{{ roleLabel }}</span>
        </div>
        <div class="head-actions">
          <RouterLink class="btn" :to="{ name: 'knowledge-bases' }">返回列表</RouterLink>
          <RouterLink
            class="btn btn-primary"
            :to="{ name: 'chats', query: { knowledgeBaseId: String(kbId) } }"
          >
            开始问答
          </RouterLink>
          <RouterLink
            v-if="store.isOwner"
            class="btn"
            :to="{ name: 'knowledge-base-edit', params: { id: String(kbId) } }"
          >
            编辑
          </RouterLink>
          <button v-if="store.isOwner" class="btn danger" type="button" :disabled="saving" @click="onDelete">
            {{ saving ? '删除中…' : '删除' }}
          </button>
        </div>
      </header>

      <p v-if="store.current.description" class="desc">{{ store.current.description }}</p>

      <div class="section">
        <div class="section-head">
          <h2>问答</h2>
          <span class="muted">基于知识库内已索引的资料回答</span>
        </div>

        <div class="ask-box">
          <textarea
            v-model="question"
            class="ask-input"
            rows="3"
            placeholder="输入问题，例如：这个知识库主要讲了什么？"
            @keydown.ctrl.enter.prevent="ask"
          ></textarea>
          <div class="ask-actions">
            <button class="btn" type="button" :disabled="asking || question.trim() === ''" @click="ask">
              {{ asking ? '回答中…' : '提问' }}
            </button>
          </div>
        </div>

        <p v-if="askError !== ''" class="form-error">{{ askError }}</p>

        <div v-if="answer !== ''" class="answer">
          <MarkdownRenderer :content="answer" />
        </div>

        <ul v-if="citations.length > 0" class="citations">
          <li
            v-for="(citation, index) in citations"
            :key="`${citation.resourceType}-${citation.resourceId}-${index}`"
            class="citation"
          >
            <div class="citation-head">
              <strong>{{ citation.resourceName }}</strong>
              <span class="muted">{{ citation.resourceType === 'NOTE' ? '笔记' : '文件' }}</span>
            </div>
            <p class="snippet">{{ citation.snippet }}</p>
          </li>
        </ul>
      </div>

      <div class="section">
        <div class="section-head">
          <h2>成员</h2>
          <button v-if="store.isOwner" class="btn" type="button" @click="toggleInvite">
            {{ inviteOpen ? '收起' : '添加成员' }}
          </button>
        </div>

        <div v-if="inviteOpen" class="invite">
          <div class="invite-row">
            <input
              v-model="inviteKeyword"
              type="search"
              placeholder="输入用户名或昵称，回车搜索"
              class="invite-input"
              aria-label="搜索要邀请的用户"
              @keyup.enter="searchUsers"
            />
            <select v-model="inviteRole" class="role-select" aria-label="成员角色">
              <option value="VIEWER">只读</option>
              <option value="EDITOR">编辑</option>
            </select>
            <button class="btn" type="button" :disabled="inviteBusy" @click="searchUsers">
              {{ inviteBusy ? '检索中…' : '搜索' }}
            </button>
          </div>
          <ul v-if="inviteResults.length > 0" class="invite-list">
            <li v-for="user in inviteResults" :key="user.id" class="invite-item">
              <span class="invite-name">
                <strong>{{ user.nickname ?? user.username }}</strong>
                <span class="muted">@{{ user.username }}</span>
              </span>
              <button class="btn" type="button" :disabled="inviteBusy" @click="inviteUser(user)">
                邀请
              </button>
            </li>
          </ul>
          <p v-else-if="inviteSearched" class="muted empty">没有匹配的用户，或对方已在成员列表中。</p>
        </div>

        <p v-if="store.members.length === 0" class="muted empty">暂无成员。</p>
        <ul v-else class="members">
          <li v-for="member in store.members" :key="member.userId" class="member card-hover">
            <div class="member-info">
              <strong>{{ member.nickname ?? member.username ?? `用户 ${member.userId}` }}</strong>
              <span v-if="member.username && member.nickname" class="muted">{{ member.username }}</span>
            </div>
            <div class="member-actions">
              <span v-if="!store.isOwner || member.memberRole === 'OWNER'" class="badge">
                {{ MEMBER_ROLE_LABELS[member.memberRole] }}
              </span>
              <select v-else :value="member.memberRole" class="role-select" @change="onRoleChange(member, $event)">
                <option value="EDITOR">编辑</option>
                <option value="VIEWER">只读</option>
              </select>
              <button
                v-if="store.isOwner && member.userId !== currentUserId"
                class="btn danger"
                type="button"
                @click="onRemoveMember(member)"
              >
                移除
              </button>
            </div>
          </li>
        </ul>
      </div>

      <div class="section">
        <div class="section-head">
          <h2>资料</h2>
          <button v-if="store.canEditResources" class="btn" type="button" @click="openPicker">
            {{ pickerOpen ? '收起' : '关联资料' }}
          </button>
        </div>

        <div v-if="pickerOpen" class="picker">
          <p v-if="pickerLoading" class="muted">加载中…</p>
          <template v-else>
            <div class="picker-group">
              <h3>我的笔记</h3>
              <p v-if="noteCandidates.length === 0" class="muted">暂无笔记。</p>
              <ul v-else class="candidates">
                <li v-for="note in noteCandidates" :key="note.id" class="candidate card-hover">
                  <span class="candidate-name">{{ note.title === '' ? '无标题' : note.title }}</span>
                  <button
                    class="btn"
                    type="button"
                    :disabled="included('NOTE', note.id)"
                    @click="addCandidate('NOTE', note.id)"
                  >
                    {{ included('NOTE', note.id) ? '已关联' : '关联' }}
                  </button>
                </li>
              </ul>
            </div>
            <div class="picker-group">
              <h3>我的文件</h3>
              <p v-if="documentCandidates.length === 0" class="muted">暂无文件。</p>
              <ul v-else class="candidates">
                <li v-for="document in documentCandidates" :key="document.id" class="candidate card-hover">
                  <span class="candidate-name">{{ document.fileName }}</span>
                  <button
                    class="btn"
                    type="button"
                    :disabled="included('DOCUMENT', document.id)"
                    @click="addCandidate('DOCUMENT', document.id)"
                  >
                    {{ included('DOCUMENT', document.id) ? '已关联' : '关联' }}
                  </button>
                </li>
              </ul>
            </div>
          </template>
        </div>

        <p v-if="store.resources.length === 0" class="muted empty">还没有关联资料。</p>
        <ul v-else class="list">
          <ResourceItem
            v-for="resource in store.resources"
            :key="resourceKey(resource.resourceType, resource.resourceId)"
            :resource="resource"
            :can-remove="store.canEditResources"
            @remove="onRemoveResource"
            @open="openResource"
          />
        </ul>
      </div>
    </template>
  </section>

  <div v-if="preview !== null" class="preview-mask" @click.self="closePreview">
    <div class="preview" role="dialog" aria-modal="true" :aria-label="preview.title">
      <header class="preview-head">
        <div class="preview-heading">
          <p class="preview-eyebrow">{{ preview.resourceType === 'NOTE' ? '笔记' : '文件' }}</p>
          <h3 class="preview-title">{{ preview.title }}</h3>
        </div>
        <button class="btn" type="button" @click="closePreview">关闭</button>
      </header>

      <div class="preview-body">
        <p v-if="preview.loading" class="muted">加载中…</p>
        <MarkdownRenderer v-else-if="preview.resourceType === 'NOTE'" :content="preview.content" />
        <pre v-else class="preview-pre">{{ preview.content }}</pre>
      </div>

      <footer class="preview-foot">
        <span class="muted">
          {{ preview.resourceType === 'NOTE' ? '改动会同步回该笔记，并触发重新索引' : '文件为上传的原始内容，暂不支持在线编辑' }}
        </span>
        <button class="btn btn-primary" type="button" @click="editPreview">
          {{ preview.resourceType === 'NOTE' ? '编辑笔记' : '去文件页' }}
        </button>
      </footer>
    </div>
  </div>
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
  gap: 16px;
  margin-bottom: 8px;
}
.head-main {
  display: flex;
  align-items: center;
  gap: 12px;
}
h1 {
  margin: 0;
  font-size: 22px;
}
h2 {
  margin: 0;
  font-size: 17px;
}
h3 {
  margin: 0 0 8px;
  font-size: 14px;
  color: var(--fg-muted);
}
.head-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.badge {
  padding: 1px 8px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  color: var(--fg-muted);
  font-size: 12px;
  white-space: nowrap;
}
.desc {
  color: var(--fg-muted);
  margin: 0 0 20px;
}
.section {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--border);
}
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 12px;
}
.muted {
  color: var(--fg-muted);
}
.empty {
  padding: 24px 0;
  text-align: center;
}
.danger {
  color: var(--danger);
  padding: 4px 10px;
  font-size: 13px;
}
.members,
.list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.member {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 14px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg);
}
.member-info {
  min-width: 0;
  display: flex;
  align-items: baseline;
  gap: 8px;
  flex-wrap: wrap;
}
.member-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}
.role-select {
  padding: 4px 8px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg);
  color: var(--fg);
  font-family: inherit;
  font-size: 13px;
  outline: none;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}
.role-select:focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--accent) 16%, transparent);
}
.invite {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 12px 14px;
  border: 1px dashed var(--border-strong);
  border-radius: var(--radius);
  background: var(--bg-soft);
}
.invite-row {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.invite-input {
  flex: 1;
  min-width: 180px;
  padding: 6px 10px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg);
  color: var(--fg);
  font-family: inherit;
  font-size: 13px;
  outline: none;
}
.invite-input:focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--accent) 16%, transparent);
}
.invite-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.invite-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 8px 10px;
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: var(--radius);
}
.invite-name {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 13px;
}
.picker {
  margin-bottom: 16px;
  padding: 14px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg-soft);
}
.picker-group + .picker-group {
  margin-top: 16px;
}
.candidates {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.candidate {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 6px 10px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg);
}
.candidate-name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.candidate .btn {
  padding: 4px 12px;
  font-size: 13px;
}
.candidate .btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
.ask-box {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.ask-input {
  width: 100%;
  padding: 10px 12px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg);
  color: var(--fg);
  font-family: inherit;
  font-size: 14px;
  resize: vertical;
  outline: none;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}
.ask-input:focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--accent) 16%, transparent);
}
.ask-actions {
  display: flex;
  justify-content: flex-end;
}
.answer {
  margin-top: 16px;
  padding: 14px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg-soft);
}
.citations {
  list-style: none;
  margin: 16px 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.citation {
  padding: 10px 14px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg);
  font-size: 13px;
}
.citation-head {
  display: flex;
  align-items: baseline;
  gap: 8px;
}
.citation .snippet {
  margin: 6px 0 0;
  color: var(--fg-muted);
  line-height: 1.5;
}
@media (max-width: 640px) {
  .head {
    align-items: flex-start;
    flex-direction: column;
  }
  .head-actions {
    width: 100%;
  }
}

/* 资料预览弹层 */
.preview-mask {
  position: fixed;
  inset: 0;
  z-index: 60;
  display: grid;
  place-items: center;
  padding: 24px;
  background: rgba(31, 27, 22, 0.35);
}
.preview {
  display: flex;
  flex-direction: column;
  width: min(760px, 100%);
  max-height: 82vh;
  overflow: hidden;
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  box-shadow: 0 18px 40px rgba(31, 27, 22, 0.22);
}
.preview-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--border);
}
.preview-heading {
  min-width: 0;
}
.preview-eyebrow {
  margin: 0 0 4px;
  font-size: 11px;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  color: var(--fg-subtle);
}
.preview-title {
  margin: 0;
  font-size: 18px;
  color: var(--fg);
}
.preview-body {
  flex: 1;
  overflow-y: auto;
  padding: 18px 20px;
}
.preview-pre {
  margin: 0;
  font-family: inherit;
  font-size: 13px;
  line-height: 1.7;
  color: var(--fg);
  white-space: pre-wrap;
  word-break: break-word;
}
.preview-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 20px;
  background: var(--bg-soft);
  border-top: 1px solid var(--border);
}
</style>
