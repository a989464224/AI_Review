<script setup lang="ts">
import { computed } from 'vue'
import { formatPercent } from '../../utils/dashboard'

/** 额度进度条：使用率越高越醒目，接近上限自动转警示色。 */
const props = withDefaults(defineProps<{ percent: number; tone?: 'auto' | 'accent' }>(), {
  tone: 'auto',
})

const resolved = computed<'accent' | 'warning' | 'danger'>(() => {
  if (props.tone === 'accent') return 'accent'
  if (props.percent >= 90) return 'danger'
  if (props.percent >= 70) return 'warning'
  return 'accent'
})

const width = computed(() => `${Math.min(Math.max(props.percent, 0), 100)}%`)
</script>

<template>
  <div class="usage-bar" :class="`usage-bar--${resolved}`">
    <div class="usage-bar__track">
      <div class="usage-bar__fill" :style="{ width }" />
    </div>
    <span class="usage-bar__value">{{ formatPercent(percent) }}</span>
  </div>
</template>

<style scoped>
.usage-bar {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-width: 0;
}

.usage-bar__track {
  flex: 1;
  height: 6px;
  min-width: 48px;
  overflow: hidden;
  background: var(--bg-soft);
  border-radius: var(--radius-pill);
}

.usage-bar__fill {
  height: 100%;
  border-radius: var(--radius-pill);
  background: var(--accent);
  transition: width 360ms ease;
}

.usage-bar--warning .usage-bar__fill {
  background: var(--warning);
}

.usage-bar--danger .usage-bar__fill {
  background: var(--danger);
}

.usage-bar__value {
  flex-shrink: 0;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  color: var(--fg-muted);
}
</style>
