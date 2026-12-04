<script setup lang="ts">
import { nextTick, onMounted, onScopeDispose, ref } from 'vue'
import { errorMessage } from '../api/errors'
import { getPhotos, removePhotoTag, setPrimaryPhoto } from '../api/photos'
import type { Photo } from '../types/domain'
import PhotoImage from './PhotoImage.vue'
import PhotoUploadDialog from './PhotoUploadDialog.vue'
import PhotoPickerDialog from './PhotoPickerDialog.vue'

const props = defineProps<{ personId: string; disabled?: boolean }>()
const emit = defineEmits<{ changed: [] }>()
const busy = defineModel<boolean>('busy', { required: true })

const photos = ref<Photo[]>([])
const loading = ref(false)
const loadError = ref('')
const actionError = ref('')
const expandedPhotoId = ref<string | null>(null)
const addButton = ref<HTMLButtonElement | null>(null)
const pickerButton = ref<HTMLButtonElement | null>(null)
const uploadOpen = ref(false)
const pickerOpen = ref(false)
let request: AbortController | undefined
let disposed = false

onScopeDispose(() => {
  disposed = true
  request?.abort()
})

async function loadPhotos() {
  if (disposed) return
  request?.abort()
  const controller = new AbortController()
  request = controller
  loading.value = true
  loadError.value = ''
  try {
    const result = await getPhotos(props.personId, controller.signal)
    if (!controller.signal.aborted) photos.value = result
  } catch (error) {
    if (!controller.signal.aborted) loadError.value = errorMessage(error, 'Не удалось загрузить фотографии')
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}

onMounted(loadPhotos)

async function changePhotos(action: () => Promise<unknown>, fallback: string) {
  if (busy.value || props.disabled) return
  busy.value = true
  actionError.value = ''
  try {
    await action()
    if (!disposed) {
      emit('changed')
      await loadPhotos()
    }
  } catch (error) {
    if (!disposed) actionError.value = errorMessage(error, fallback)
  } finally {
    busy.value = false
  }
}

function openUpload() {
  actionError.value = ''
  uploadOpen.value = true
}

async function closeUpload() {
  uploadOpen.value = false
  await nextTick()
  addButton.value?.focus()
}

function onPhotoSaved() {
  emit('changed')
  void closeUpload()
  void loadPhotos()
}

function openPicker() {
  actionError.value = ''
  pickerOpen.value = true
}

async function closePicker() {
  pickerOpen.value = false
  await nextTick()
  pickerButton.value?.focus()
}

function onPhotoAttached() {
  emit('changed')
  void closePicker()
  void loadPhotos()
}

function makePrimary(photoId: string) {
  return changePhotos(() => setPrimaryPhoto(props.personId, photoId), 'Не удалось выбрать главное фото')
}

function removeFromGallery(photoId: string) {
  if (!confirm('Убрать фотографию из карточки? Снимок останется в фототеке дерева.')) return
  return changePhotos(async () => {
    await removePhotoTag(props.personId, photoId)
    if (expandedPhotoId.value === photoId) expandedPhotoId.value = null
  }, 'Не удалось убрать фотографию')
}

function togglePhoto(photoId: string) {
  expandedPhotoId.value = expandedPhotoId.value === photoId ? null : photoId
}

function photoAction(photo: Photo, index: number): string {
  const action = expandedPhotoId.value === photo.id ? 'Свернуть фото' : 'Развернуть фото'
  return `${action} ${index + 1}`
}
</script>

<template>
  <div :aria-busy="loading || busy">
    <p v-if="loadError" class="photo-error" role="alert">
      {{ loadError }}
      <button type="button" class="btn btn-ghost small" @click="loadPhotos">Повторить</button>
    </p>
    <p v-else-if="loading && !photos.length" class="hint">Загрузка фотографий…</p>
    <p v-else-if="!photos.length" class="hint">Фотографий пока нет.</p>

    <ul v-if="photos.length" class="photo-list">
      <li v-for="(photo, index) in photos" :key="photo.id" :class="{ 'is-expanded': expandedPhotoId === photo.id }">
        <button type="button" class="thumbnail"
          :aria-label="photoAction(photo, index)" :title="expandedPhotoId === photo.id ? 'Свернуть фото' : 'Развернуть фото'"
          :aria-expanded="expandedPhotoId === photo.id" @click="togglePhoto(photo.id)"
        >
          <PhotoImage :photo-id="photo.id" variant="thumbnail" alt="">
            <span>Загрузка…</span>
            <template #error><span>Нет миниатюры</span></template>
          </PhotoImage>
          <span class="thumbnail-toggle" aria-hidden="true">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
              stroke-width="2" stroke-linecap="round" stroke-linejoin="round" focusable="false"
            >
              <path v-if="expandedPhotoId === photo.id" d="M4 20l6-6m0 5v-5H5M20 4l-6 6m5 0h-5V5" />
              <path v-else d="M14 10l6-6m-5 0h5v5M10 14l-6 6m5 0H4v-5" />
            </svg>
          </span>
        </button>
        <div class="photo-details">
          <strong v-if="photo.primary">Главное фото</strong>
        </div>
        <div class="photo-actions">
          <button v-if="!photo.primary" type="button" class="btn btn-ghost small" :disabled="disabled || busy || loading" @click="makePrimary(photo.id)">
            Сделать главным
          </button>
          <button type="button" class="btn btn-ghost small" :disabled="disabled || busy || loading" @click="removeFromGallery(photo.id)">
            Убрать
          </button>
        </div>
      </li>
    </ul>

    <div class="add-photo photo-actions">
      <button ref="addButton" type="button" class="btn small" :disabled="disabled || busy" @click="openUpload">
        Загрузить новое фото
      </button>
      <button ref="pickerButton" type="button" class="btn btn-ghost small" :disabled="disabled || busy" @click="openPicker">
        Выбрать из фототеки
      </button>
    </div>
    <PhotoUploadDialog
      v-if="uploadOpen"
      v-model:busy="busy"
      :person-id="personId"
      @close="closeUpload"
      @saved="onPhotoSaved"
    />
    <PhotoPickerDialog
      v-if="pickerOpen"
      v-model:busy="busy"
      :person-id="personId"
      @close="closePicker"
      @saved="onPhotoAttached"
    />
    <p v-if="actionError" class="photo-error" role="alert">{{ actionError }}</p>
  </div>
</template>

<style scoped>
.photo-list {
  padding: 0;
  margin: 0;
  list-style: none;
}
.photo-list li {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 8px 0;
  border-bottom: 1px solid #eee;
}
.thumbnail {
  position: relative;
  display: grid;
  place-items: center;
  width: 64px;
  aspect-ratio: 1;
  padding: 0;
  overflow: hidden;
  border: 0;
  border-radius: var(--photo-corner-radius);
  background: #f7f8fa;
  color: #4b5563;
  font-size: 11px;
  cursor: pointer;
}
.thumbnail :deep(img) {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.thumbnail-toggle {
  position: absolute;
  top: 4px;
  left: 4px;
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  border-radius: 4px;
  background: #111827cc;
  color: #fff;
}
.is-expanded .thumbnail {
  width: min(100%, 320px);
}
.is-expanded .thumbnail-toggle {
  top: 10px;
  left: 10px;
  width: 28px;
  height: 28px;
}
.photo-details {
  flex: 1;
  min-width: 90px;
  display: grid;
  gap: 2px;
  font-size: 12px;
  overflow-wrap: anywhere;
}
.photo-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}
.add-photo {
  margin-top: 8px;
}
.hint, .photo-error {
  margin: 4px 0;
  font-size: 12px;
}
.hint {
  color: #6b7280;
}
.photo-error {
  color: #b42318;
}
</style>
