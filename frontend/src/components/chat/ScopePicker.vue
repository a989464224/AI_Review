<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useKnowledgeBasesStore } from '../../stores/knowledgeBases'
import type { ScopedResource, SelectedScope } from '../../types/chat'

const props = defineProps<{ knowledgeBaseId?: number; modelValue: SelectedScope }>()
const emit = defineEmits<{ 'update:modelValue': [scope: SelectedScope] }>()

const kbStore = useKnowledgeBasesStore()
const mode = ref<'kb' | 'resources'>(props.modelValue.knowledgeBaseId === undefined ? 'resources' : 'kb')
const selectedKbId = ref<number | null>(props.modelValue.knowledgeBaseId ?? props.knowledgeBaseId ?? null)
const selectedResources = ref<ScopedResource[]>(props.modelValue.resourceIds ?? [])

const indexedResources = computed(() => kbStore.resources.filter((item) => item.indexStatus === 'INDEXED'))

function emitScope(): void {
  if (mode.value === 'kb') {
    emit('update:modelValue', selectedKbId.value === null ? {} : { knowledgeBaseId: selectedKbId.value })
    return
  }
  emit('update:modelValue', selectedResources.value.length === 0 ? {} : { resourceIds: [...selectedResources.value] })
}

function onModeChange(next: 'kb' | 'resources'): void {
  mode.value = next
  if (next === 'resources' && selectedResources.value.length === 0 && selectedKbId.value !== null) {
    void loadResources(selectedKbId.value)
  }
  emitScope()
}

function onKbChange(): void {
  selectedResources.value = []
  if (selectedKbId.value === null) {
    emitScope()
    return
  }
  void loadResources(selectedKbId.value)
  emitScope()
}

async function loadResources(id: number): Promise<void> {
  try {
    await kbStore.fetchResources(id)
  } catch {
    // 资源列表加载失败时保留空列表，错误由问答页统一提示
  }
}

function toggleResource(resourceType: 'NOTE' | 'DOCUMENT', resourceId: number): void {
  const index = selectedResources.value.findIndex(
    (item) => item.resourceType === resourceType && item.resourceId === resourceId,
  )
  if (index >= 0) selectedResources.value.splice(index, 1)
  else selectedResources.value.push({ resourceType, resourceId })
  emitScope()
}

function isSelected(resourceType: 'NOTE' | 'DOCUMENT', resourceId: number): boolean {
  return selectedResources.value.some(
    (item) => item.resourceType === resourceType && item.resourceId === resourceId,
  )
}

watch(
  () => props.knowledgeBaseId,
  (id) => {
    if (id === undefined) return
    mode.value = 'kb'
    selectedKbId.value = id
    emitScope()
  },
)

onMounted(async () => {
  try {
    await kbStore.fetchList()
  } catch {
    // 知识库列表加载失败不阻塞页面，用户仍可看到空态
  }
  if (selectedKbId.value !== null) await loadResources(selectedKbId.value)
})
</script>

<template>
  <section class="scope">
    <div class="scope__head">
      <h3>本次问答范围</h3>
      <div class="scope__modes">
        <label><input type="radio" :checked="mode === 'kb'" @change="onModeChange('kb')" /> 整个知识库</label>
        <label><input type="radio" :checked="mode === 'resources'" @change="onModeChange('resources')" /> 指定资料</label>
      </div>
    </div>

    <template v-if="mode === 'kb'">
      <label class="scope__field">
        知识库
        <select v-model="selectedKbId" @change="onKbChange">
          <option :value="null">请选择</option>
          <option v-for="kb in kbStore.list" :key="kb.id" :value="kb.id">{{ kb.name }}</option>
        </select>
      </label>
    </template>

    <template v-else>
      <label class="scope__field">
        资料所属知识库
        <select v-model="selectedKbId" @change="onKbChange">
          <option :value="null">请选择</option>
          <option v-for="kb in kbStore.list" :key="kb.id" :value="kb.id">{{ kb.name }}</option>
        </select>
      </label>
      <p v-if="selectedKbId === null" class="muted">先选择一个知识库以查看其中资料。</p>
      <p v-else-if="indexedResources.length === 0" class="muted">该知识库暂无已完成索引的资料。</p>
      <ul v-else class="scope__resources">
        <li v-for="resource in indexedResources" :key="`${resource.resourceType}-${resource.resourceId}`">
          <label>
            <input
              type="checkbox"
              :checked="isSelected(resource.resourceType, resource.resourceId)"
              @change="toggleResource(resource.resourceType, resource.resourceId)"
            />
            {{ resource.name ?? `${resource.resourceType} ${resource.resourceId}` }}
          </label>
        </li>
      </ul>
    </template>
  </section>
</template>

<style scoped>
.scope {
  padding: 14px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg-soft);
}
.scope__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
}
h3 {
  margin: 0;
  font-size: 15px;
}
.scope__modes {
  display: flex;
  gap: 12px;
  font-size: 13px;
  color: var(--fg-muted);
}
.scope__field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin-top: 12px;
  font-size: 13px;
  color: var(--fg-muted);
}
select {
  padding: 6px 10px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg);
  color: var(--fg);
  font-family: inherit;
}
.scope__resources {
  list-style: none;
  margin: 10px 0 0;
  padding: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
  font-size: 13px;
}
.muted {
  color: var(--fg-muted);
  font-size: 13px;
}
</style>
