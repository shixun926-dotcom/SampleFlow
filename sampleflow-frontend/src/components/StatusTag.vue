<template>
  <span class="sf-tag">
    <i class="dot" :style="{ background: color }"></i>
    {{ label }}
  </span>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { STATUS_LABEL, STATUS_TONE, TONE_COLOR } from '@/types'

const props = defineProps<{ status: string }>()

const label = computed(() => STATUS_LABEL[props.status] || props.status)
const color = computed(() => {
  const tone = STATUS_TONE[props.status] || 'slate'
  return TONE_COLOR[tone]
})
</script>
