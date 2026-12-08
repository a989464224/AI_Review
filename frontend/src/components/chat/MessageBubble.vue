<script setup lang="ts">
import MarkdownRenderer from '../markdown/MarkdownRenderer.vue'
import CitationCard from './CitationCard.vue'
import type { ChatMessage } from '../../types/chat'

defineProps<{ message: ChatMessage }>()
</script>

<template>
  <article class="bubble" :class="`bubble--${message.role}`">
    <div class="bubble__role">{{ message.role === 'user' ? '我' : '助手' }}</div>
    <div class="bubble__content">
      <p v-if="message.role === 'user'" class="plain">{{ message.content }}</p>
      <MarkdownRenderer v-else :content="message.content" />
      <div v-if="message.role === 'assistant' && message.citations?.length" class="citations">
        <p class="citations__title">引用</p>
        <CitationCard v-for="citation in message.citations" :key="citation.chunkId" :citation="citation" />
      </div>
    </div>
    <time class="bubble__time">{{ message.createdAt }}</time>
  </article>
</template>

<style scoped>
.bubble {
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr);
  gap: 10px;
  padding: 12px 0;
  border-bottom: 1px solid var(--border);
}
.bubble--user {
  grid-template-columns: 44px minmax(0, 1fr);
}
.bubble__role {
  font-size: 12px;
  color: var(--fg-muted);
  padding-top: 2px;
}
.bubble__content {
  min-width: 0;
}
.plain {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
}
.bubble__time {
  grid-column: 2;
  font-size: 11px;
  color: var(--fg-subtle);
}
.citations {
  margin-top: 10px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.citations__title {
  margin: 0;
  font-size: 12px;
  color: var(--fg-muted);
}
</style>
