<script setup lang="ts">
import { computed, onMounted, onScopeDispose, ref, watchPostEffect } from 'vue'
import { errorMessage } from '../api/errors'
import { uploadTreePhoto } from '../api/photoLibrary'
import { uploadPhoto } from '../api/photos'

const props = defineProps<{ personId?: string }>()
const emit = defineEmits<{ close: []; saved: [photoId: string] }>()
const busy = defineModel<boolean>('busy', { required: true })

const dialog = ref<HTMLDialogElement | null>(null)
const image = ref<HTMLImageElement | null>(null)
const avatar = ref<HTMLCanvasElement | null>(null)
const file = ref<File | null>(null)
const source = ref('')
const error = ref('')
const width = ref(0)
const height = ref(0)
const scale = ref(100)
const left = ref(0)
const top = ref(0)
const size = computed(() => Math.max(1, Math.min(width.value, height.value) * scale.value / 100))
const ready = computed(() => !!file.value && width.value > 0 && height.value > 0)
const cropStyle = computed(() => ({
  left: `${100 * left.value / width.value}%`,
  top: `${100 * top.value / height.value}%`,
  width: `${100 * size.value / width.value}%`,
  height: `${100 * size.value / height.value}%`,
}))
let drag: { pointerId: number; offsetX: number; offsetY: number } | null = null

onMounted(() => dialog.value?.showModal())
onScopeDispose(() => {
  if (source.value) URL.revokeObjectURL(source.value)
})
watchPostEffect(() => {
  if (ready.value && image.value && avatar.value) drawCrop(avatar.value, image.value)
})

function chooseFile(event: Event) {
  const input = event.target as HTMLInputElement
  const selected = input.files?.[0]
  if (source.value) URL.revokeObjectURL(source.value)
  source.value = ''
  file.value = null
  width.value = 0
  height.value = 0
  drag = null
  error.value = ''
  if (!selected) return
  if (!selected.size || selected.size > 10 * 1024 * 1024 ||
    (selected.type && !['image/jpeg', 'image/png'].includes(selected.type))) {
    error.value = 'Выберите файл JPEG или PNG размером до 10 МБ.'
    input.value = ''
    return
  }
  file.value = selected
  source.value = URL.createObjectURL(selected)
}

function readDimensions(event: Event) {
  const loaded = event.currentTarget as HTMLImageElement
  if (loaded.src !== source.value) return
  if (loaded.naturalWidth * loaded.naturalHeight > 20_000_000) {
    error.value = 'Размер фото должен быть не больше 20 мегапикселей.'
    return
  }
  width.value = loaded.naturalWidth
  height.value = loaded.naturalHeight
  scale.value = 100
  placeCrop((width.value - size.value) / 2, (height.value - size.value) / 2)
}

function imageError(event: Event) {
  if ((event.currentTarget as HTMLImageElement).src === source.value) {
    error.value = 'Не удалось открыть выбранное изображение.'
  }
}

function placeCrop(x: number, y: number) {
  left.value = Math.max(0, Math.min(x, width.value - size.value))
  top.value = Math.max(0, Math.min(y, height.value - size.value))
}

function resizeCrop(event: Event) {
  const centerX = left.value + size.value / 2
  const centerY = top.value + size.value / 2
  scale.value = Number((event.target as HTMLInputElement).value)
  placeCrop(centerX - size.value / 2, centerY - size.value / 2)
}

function position(event: PointerEvent) {
  const bounds = (event.currentTarget as HTMLElement).getBoundingClientRect()
  return {
    x: (event.clientX - bounds.left) * width.value / bounds.width,
    y: (event.clientY - bounds.top) * height.value / bounds.height,
  }
}

function beginDrag(event: PointerEvent) {
  if (!ready.value || busy.value || event.button !== 0 || drag) return
  const stage = event.currentTarget as HTMLElement
  const { x, y } = position(event)
  const inCrop = x >= left.value && x <= left.value + size.value && y >= top.value && y <= top.value + size.value
  drag = {
    pointerId: event.pointerId,
    offsetX: inCrop ? x - left.value : size.value / 2,
    offsetY: inCrop ? y - top.value : size.value / 2,
  }
  stage.setPointerCapture(event.pointerId)
  moveDrag(event)
}

function moveDrag(event: PointerEvent) {
  if (drag?.pointerId !== event.pointerId) return
  const { x, y } = position(event)
  placeCrop(x - drag.offsetX, y - drag.offsetY)
}

function endDrag(event: PointerEvent) {
  if (drag?.pointerId === event.pointerId) drag = null
}

function moveWithKeys(event: KeyboardEvent) {
  if (!ready.value || busy.value) return
  const step = Math.max(1, size.value * (event.shiftKey ? 0.1 : 0.02))
  switch (event.key) {
    case 'ArrowLeft': placeCrop(left.value - step, top.value); break
    case 'ArrowRight': placeCrop(left.value + step, top.value); break
    case 'ArrowUp': placeCrop(left.value, top.value - step); break
    case 'ArrowDown': placeCrop(left.value, top.value + step); break
    default: return
  }
  event.preventDefault()
}

function drawCrop(canvas: HTMLCanvasElement, sourceImage: HTMLImageElement) {
  const context = canvas.getContext('2d')
  if (!context) return false
  context.clearRect(0, 0, canvas.width, canvas.height)
  context.drawImage(sourceImage, left.value, top.value, size.value, size.value, 0, 0, canvas.width, canvas.height)
  return true
}

function makePreview(sourceImage: HTMLImageElement): Promise<Blob> {
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = Math.min(320, Math.max(1, Math.floor(size.value)))
  if (!drawCrop(canvas, sourceImage)) throw new Error('Canvas unavailable')
  return new Promise((resolve, reject) => {
    canvas.toBlob((blob) => blob ? resolve(blob) : reject(new Error('Preview unavailable')), 'image/png')
  })
}

async function submit() {
  if (busy.value || !ready.value || !image.value || !file.value) return
  error.value = ''
  busy.value = true
  try {
    const preview = await makePreview(image.value)
    const photo = props.personId
      ? await uploadPhoto(props.personId, file.value, preview)
      : await uploadTreePhoto(file.value, preview)
    dialog.value?.close()
    emit('saved', photo.id)
  } catch (failure) {
    error.value = errorMessage(failure, 'Не удалось подготовить или загрузить фотографию.')
  } finally {
    busy.value = false
  }
}

function close() {
  if (busy.value) return
  dialog.value?.close()
  emit('close')
}
</script>

<template>
  <dialog ref="dialog" class="upload-dialog" aria-labelledby="photo-upload-title" @cancel.prevent="close">
    <form class="upload-form" @submit.prevent="submit">
      <h3 id="photo-upload-title">Добавить фотографию</h3>
      <label>Файл
        <input type="file" accept="image/jpeg,image/png" autofocus :disabled="busy" @change="chooseFile" />
      </label>
      <template v-if="source">
        <p v-if="ready" id="photo-crop-hint">Перетащите рамку на нужную часть фото или переместите её клавишами со стрелками.</p>
        <div
          class="crop-stage"
          :class="{ 'is-ready': ready }"
          :tabindex="ready ? 0 : undefined"
          :aria-label="ready ? 'Область миниатюры' : undefined"
          :aria-describedby="ready ? 'photo-crop-hint' : undefined"
          @pointerdown="beginDrag"
          @pointermove="moveDrag"
          @pointerup="endDrag"
          @pointercancel="endDrag"
          @lostpointercapture="endDrag"
          @keydown="moveWithKeys"
        >
          <img ref="image" :src="source" alt="Выбранная фотография" draggable="false" @load="readDimensions" @error="imageError" />
          <span v-if="ready" class="crop-frame" :style="cropStyle" aria-hidden="true"></span>
        </div>
        <div v-if="ready" class="crop-controls">
          <label>Размер области
            <input type="range" min="10" max="100" :value="scale" :disabled="busy" @input="resizeCrop" />
          </label>
          <figure class="avatar-preview">
            <canvas ref="avatar" width="64" height="64" role="img" aria-label="Миниатюра фото на дереве"></canvas>
            <figcaption>На дереве</figcaption>
          </figure>
        </div>
      </template>
      <p v-else class="optional">JPEG или PNG, до 10 МБ.</p>
      <p v-if="error" class="upload-error" role="alert">{{ error }}</p>
      <div class="upload-actions">
        <button type="button" class="btn btn-ghost" :disabled="busy" @click="close">Отмена</button>
        <button type="submit" class="btn" :disabled="busy || !ready">
          {{ busy ? 'Сохраняем…' : 'Добавить фото' }}
        </button>
      </div>
    </form>
  </dialog>
</template>

<style scoped>
.upload-dialog {
  width: min(500px, calc(100vw - 24px));
  max-height: calc(100dvh - 24px);
  overflow: auto;
  padding: 18px;
  border: 1px solid #d6dbe3;
  border-radius: 12px;
  color: #1c1e21;
}
.upload-dialog::backdrop { background: rgba(20, 24, 30, 0.48); }
.upload-form {
  display: grid;
  gap: 10px;
}
.upload-form h3, .upload-form p { margin: 0; }
.upload-form label {
  display: grid;
  gap: 4px;
  font-size: 13px;
  color: #374151;
}
.upload-form input {
  min-width: 0;
  max-width: 100%;
  font: inherit;
}
.optional, #photo-crop-hint {
  font-size: 12px;
  color: #4b5563;
}
.crop-stage {
  position: relative;
  justify-self: center;
  max-width: 100%;
  overflow: hidden;
  background: #e5e7eb;
  user-select: none;
}
.crop-stage.is-ready { cursor: move; touch-action: none; }
.crop-stage img {
  display: block;
  max-width: 100%;
  max-height: min(42dvh, 390px);
  pointer-events: none;
}
.crop-frame {
  position: absolute;
  border: 2px solid #fff;
  border-radius: var(--photo-corner-radius);
  box-shadow: 0 0 0 1px #111, 0 0 0 150vmax rgba(15, 23, 42, .55);
  pointer-events: none;
}
.crop-controls {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 16px;
  align-items: center;
}
.avatar-preview {
  display: grid;
  justify-items: center;
  gap: 4px;
  margin: 0;
  color: #4b5563;
  font-size: 12px;
}
.avatar-preview canvas {
  display: block;
  border-radius: var(--photo-corner-radius);
  background: #eee;
}
.upload-error { color: #b42318; font-size: 13px; }
.upload-actions {
  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
