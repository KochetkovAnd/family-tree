<script setup lang="ts">
import { ref, watch } from 'vue'
import { getPhotoFile, type PhotoVariant } from '../api/photos'

const props = defineProps<{
  photoId: string
  variant: PhotoVariant
  alt: string
}>()

const src = ref('')
const failed = ref(false)

watch(
  [() => props.photoId, () => props.variant],
  async ([photoId, variant], _, onCleanup) => {
    const controller = new AbortController()
    let url = ''

    onCleanup(() => {
      controller.abort()
      if (url) URL.revokeObjectURL(url)
    })

    src.value = ''
    failed.value = false
    try {
      const file = await getPhotoFile(photoId, variant, controller.signal)
      if (controller.signal.aborted) return
      url = URL.createObjectURL(file)
      src.value = url
    } catch {
      if (!controller.signal.aborted) failed.value = true
    }
  },
  { immediate: true },
)
</script>

<template>
  <img v-if="src && !failed" :src="src" :alt="alt" draggable="false" @error="failed = true" />
  <slot v-else-if="failed" name="error" />
  <slot v-else />
</template>
