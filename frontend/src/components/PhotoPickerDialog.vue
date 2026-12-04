<script setup lang="ts">
import { onMounted, onScopeDispose, ref } from 'vue'
import { errorMessage } from '../api/errors'
import { getTreePhotos, tagPhoto, type TreePhoto } from '../api/photoLibrary'
import PhotoImage from './PhotoImage.vue'

const props = defineProps<{ personId: string }>()
const emit = defineEmits<{ close: []; saved: [] }>()
const busy = defineModel<boolean>('busy', { required: true })

const dialog = ref<HTMLDialogElement | null>(null)
const photos = ref<TreePhoto[]>([])
const selected = ref<string | null>(null)
const loading = ref(false)
const loadError = ref('')
const saveError = ref('')
let request: AbortController | undefined

onMounted(() => {
  dialog.value?.showModal()
  void load()
})
onScopeDispose(() => request?.abort())

async function load() {
  request?.abort()
  const controller = new AbortController()
  request = controller
  loading.value = true
  loadError.value = ''
  try {
    const result = await getTreePhotos(controller.signal)
    if (!controller.signal.aborted) {
      photos.value = result.filter(photo => !photo.personIds.includes(props.personId))
    }
  } catch (error) {
    if (!controller.signal.aborted) loadError.value = errorMessage(error, 'Не удалось загрузить фототеку')
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}

async function attach() {
  const photoId = selected.value
  if (!photoId || loading.value || busy.value) return
  busy.value = true
  saveError.value = ''
  try {
    await tagPhoto(props.personId, photoId)
    dialog.value?.close()
    emit('saved')
  } catch (error) {
    saveError.value = errorMessage(error, 'Не удалось добавить фото')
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
  <dialog ref="dialog" class="photo-picker" aria-labelledby="photo-picker-title" @cancel.prevent="close">
    <form class="picker-form" :aria-busy="loading || busy" @submit.prevent="attach">
      <h3 id="photo-picker-title">Выбрать из фототеки</h3>
      <p v-if="loading" class="picker-status">Загрузка фотографий…</p>
      <div v-else-if="loadError" class="picker-error" role="alert">
        <p>{{ loadError }}</p>
        <button type="button" class="btn btn-ghost small" @click="load">Повторить</button>
      </div>
      <p v-else-if="!photos.length" class="picker-status">
        В фототеке нет снимков, которые можно добавить в эту карточку.
      </p>
      <ul v-else class="picker-grid">
        <li v-for="(photo, index) in photos" :key="photo.id">
          <button type="button" class="picker-photo" :aria-label="`Выбрать фото ${index + 1}`"
            :aria-pressed="selected === photo.id" :disabled="busy" @click="selected = photo.id"
          >
            <PhotoImage :photo-id="photo.id" variant="thumbnail" alt="">
              <span>Загрузка…</span>
              <template #error><span>Нет миниатюры</span></template>
            </PhotoImage>
            <span v-if="selected === photo.id" class="picker-selected" aria-hidden="true">✓</span>
          </button>
        </li>
      </ul>
      <p v-if="saveError" class="picker-error" role="alert">{{ saveError }}</p>
      <div class="picker-actions">
        <button type="button" class="btn btn-ghost" :disabled="busy" @click="close">Отмена</button>
        <button type="submit" class="btn" :disabled="busy || loading || !selected">
          {{ busy ? 'Добавляем…' : 'Добавить в карточку' }}
        </button>
      </div>
    </form>
  </dialog>
</template>

<style scoped>
.photo-picker {
  width: min(500px, calc(100vw - 24px));
  max-height: calc(100dvh - 24px);
  overflow: auto;
  padding: 18px;
  border: 1px solid #d6dbe3;
  border-radius: 12px;
  color: #1c1e21;
}
.photo-picker::backdrop { background: rgba(20, 24, 30, 0.48); }
.picker-form {
  display: grid;
  gap: 12px;
}
.picker-form h3, .picker-form p { margin: 0; }
.picker-status { color: #4b5563; font-size: 13px; }
.picker-error { color: #b42318; font-size: 13px; }
.picker-error button { margin-top: 6px; }
.picker-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(76px, 1fr));
  gap: 8px;
  list-style: none;
  padding: 0;
  margin: 0;
}
.picker-photo {
  position: relative;
  display: grid;
  place-items: center;
  width: 100%;
  aspect-ratio: 1;
  padding: 0;
  overflow: hidden;
  background: #f7f8fa;
  border: 1px solid #d6dbe3;
  border-radius: var(--photo-corner-radius);
  color: #4b5563;
  font-size: 11px;
  cursor: pointer;
}
.picker-photo[aria-pressed="true"] { border-color: #3b6ea5; outline: 2px solid #3b6ea5; outline-offset: -2px; }
.picker-photo :deep(img) { width: 100%; height: 100%; object-fit: cover; }
.picker-selected {
  position: absolute;
  top: 4px;
  right: 4px;
  padding: 1px 5px;
  border-radius: 4px;
  color: #fff;
  background: #3b6ea5;
}
.picker-actions { display: flex; justify-content: flex-end; gap: 8px; flex-wrap: wrap; }
</style>
