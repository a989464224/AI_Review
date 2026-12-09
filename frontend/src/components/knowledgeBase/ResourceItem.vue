<script setup lang="ts">
import type { KnowledgeBaseResource } from '../../types/knowledgeBase'

defineProps<{ resource: KnowledgeBaseResource; canRemove: boolean }>()

const emit = defineEmits<{
  remove: [resource: KnowledgeBaseResource]
  open: [resource: KnowledgeBaseResource]
}>()
</script>

<template>
  <li class="item card-hover">
    <button class="main" type="button" :title="`查看「${resource.name ?? ''}」内容`" @click="emit('open', resource)">
      <span class="name">{{ resource.name ?? '（无标题）' }}</span>
      <span :class="['badge', resource.resourceType === 'NOTE' ? 'badge-note' : 'badge-doc']">
        {{ resource.resourceType === 'NOTE' ? '笔记' : '文件' }}
      </span>
      <span :class="['badge', { 'badge-failed': resource.indexStatus === 'FAILED' }]">{{ resource.indexStatus }}</span>
    </button>
    <button v-if="canRemove" class="btn danger" type="button" @click="emit('remove', resource)">移除</button>
  </li>
</template>

<style scoped>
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
.main {
  min-width: 0;
  flex: 1;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 0;
  text-align: left;
  color: inherit;
  background: transparent;
  border: 0;
  font: inherit;
  cursor: pointer;
}
.main:hover .name {
  color: var(--accent);
  text-decoration: underline;
}
.name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.badge {
  flex: none;
  padding: 1px 6px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  color: var(--fg-muted);
  font-size: 12px;
}
.badge-note {
  border-color: var(--accent);
  color: var(--accent);
}
.badge-doc {
  border-color: var(--fg-muted);
  color: var(--fg-muted);
}
.badge-failed {
  border-color: var(--danger);
  color: var(--danger);
}
.danger {
  color: var(--danger);
  padding: 4px 10px;
  font-size: 13px;
}
</style>
