<script setup lang="ts">
import { computed } from 'vue'
import type { Citation } from '../../types/chat'

const props = defineProps<{ citation: Citation }>()

const target = computed(() =>
  props.citation.resourceType === 'NOTE'
    ? { name: 'note-edit', params: { id: String(props.citation.resourceId) } }
    : { name: 'documents' },
)
</script>

<template>
  <RouterLink class="citation" :to="target">
    <span class="citation__ordinal">[{{ citation.ordinal }}]</span>
    <span class="citation__body">
      <strong>{{ citation.resourceName }}</strong>
      <span class="citation__snippet">{{ citation.contentSnapshot }}</span>
    </span>
  </RouterLink>
</template>

<style scoped>
.citation {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  padding: 8px 10px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg-soft);
  color: var(--fg);
  text-decoration: none;
}
.citation:hover {
  border-color: var(--accent);
}
.citation__ordinal {
  flex: none;
  color: var(--accent);
  font-size: 13px;
  font-weight: 600;
}
.citation__body {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.citation__snippet {
  color: var(--fg-muted);
  font-size: 12px;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
</style>
