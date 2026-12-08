<script setup lang="ts">
import { ref } from 'vue'

const props = withDefaults(defineProps<{ disabled?: boolean; placeholder?: string }>(), {
  disabled: false,
  placeholder: '输入问题，Enter 发送，Shift+Enter 换行',
})

const emit = defineEmits<{ submit: [question: string] }>()

const question = ref('')

function send(): void {
  const text = question.value.trim()
  if (props.disabled || text === '') return
  emit('submit', text)
  question.value = ''
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Enter' || event.shiftKey) return
  event.preventDefault()
  send()
}
</script>

<template>
  <div class="composer">
    <textarea
      v-model="question"
      class="composer__input"
      rows="3"
      :placeholder="placeholder"
      :disabled="disabled"
      @keydown="onKeydown"
    />
    <button class="btn btn-primary" type="button" :disabled="disabled || question.trim() === ''" @click="send">
      {{ disabled ? '发送中…' : '发送' }}
    </button>
  </div>
</template>

<style scoped>
.composer {
  display: flex;
  flex-direction: column;
  gap: 8px;
  align-items: flex-end;
}
.composer__input {
  width: 100%;
  box-sizing: border-box;
  resize: vertical;
  padding: 10px 12px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg);
  color: var(--fg);
  font-family: inherit;
  font-size: 14px;
  line-height: 1.6;
  outline: none;
}
.composer__input:focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--accent) 16%, transparent);
}
</style>
