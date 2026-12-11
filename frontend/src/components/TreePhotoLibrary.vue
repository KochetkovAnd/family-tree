<script setup lang="ts">
import { computed, nextTick, onMounted, onScopeDispose, ref } from 'vue'
import { errorMessage } from '../api/errors'
import { listPersons } from '../api/people'
import { deleteTreePhoto, getTreePhotos, tagPhoto, type TreePhoto } from '../api/photoLibrary'
import { removePhotoTag } from '../api/photos'
import type { Person } from '../types/domain'
import PhotoImage from './PhotoImage.vue'
import PhotoUploadDialog from './PhotoUploadDialog.vue'

const emit = defineEmits<{ close: []; changed: [] }>()
const dialog = ref<HTMLDialogElement | null>(null)
const uploadButton = ref<HTMLButtonElement | null>(null)
const closeButton = ref<HTMLButtonElement | null>(null)
const carousel = ref<HTMLElement | null>(null)
const photos = ref<TreePhoto[]>([])
const people = ref<Person[]>([])
const selectedId = ref<string | null>(null)
const query = ref('')
const loading = ref(false)
const loadingPeople = ref(false)
const loadError = ref('')
const peopleError = ref('')
const actionError = ref('')
const uploadOpen = ref(false)
const uploadBusy = ref(false)
const editing = ref(false)
const busy = computed(() => uploadBusy.value || editing.value)
const selectedIndex = computed(() => photos.value.findIndex(photo => photo.id === selectedId.value))
const selected = computed(() => photos.value[selectedIndex.value])
const peopleById = computed(() => new Map(people.value.map((person) => [person.id, person])))

const candidates = computed(() => {
  if (!selected.value) return []
  const search = query.value.trim().toLocaleLowerCase('ru')
  const tagged = new Set(selected.value.personIds)
  return people.value.filter((person) =>
    !tagged.has(person.id) && personName(person).toLocaleLowerCase('ru').includes(search),
  )
})

let photoRequest: AbortController | undefined
let peopleRequest: AbortController | undefined
let disposed = false

function personName(person: Person): string {
  return [person.lastName, person.firstName, person.middleName].filter(Boolean).join(' ')
}

function taggedName(personId: string): string {
  const person = peopleById.value.get(personId)
  return person ? personName(person) : 'Человек из дерева'
}

async function loadPhotos(preferredId = selectedId.value) {
  photoRequest?.abort()
  const request = new AbortController()
  photoRequest = request
  loading.value = true
  loadError.value = ''
  try {
    const result = await getTreePhotos(request.signal)
    if (request.signal.aborted) return
    photos.value = result
    selectedId.value = result.some((photo) => photo.id === preferredId) ? preferredId : (result[0]?.id ?? null)
    await nextTick()
    revealActiveThumbnail()
  } catch (error) {
    if (!request.signal.aborted) loadError.value = errorMessage(error, 'Не удалось загрузить фотографии')
  } finally {
    if (!request.signal.aborted) loading.value = false
  }
}

async function loadPeople() {
  peopleRequest?.abort()
  const request = new AbortController()
  peopleRequest = request
  loadingPeople.value = true
  peopleError.value = ''
  try {
    const result = await listPersons('', request.signal)
    if (!request.signal.aborted) people.value = result
  } catch (error) {
    if (!request.signal.aborted) peopleError.value = errorMessage(error, 'Не удалось загрузить людей')
  } finally {
    if (!request.signal.aborted) loadingPeople.value = false
  }
}

onMounted(() => {
  dialog.value?.showModal()
  void loadPhotos()
  void loadPeople()
})

onScopeDispose(() => {
  disposed = true
  photoRequest?.abort()
  peopleRequest?.abort()
})

function close() {
  if (busy.value || uploadOpen.value) return
  dialog.value?.close()
  emit('close')
}

async function selectPhoto(id: string) {
  if (busy.value || selectedId.value === id) return
  selectedId.value = id
  query.value = ''
  actionError.value = ''
  await nextTick()
  revealActiveThumbnail()
}

function revealActiveThumbnail() {
  const strip = carousel.value
  const active = strip?.querySelector<HTMLButtonElement>('[aria-current="true"]')
  if (!strip || !active) return
  const item = active.getBoundingClientRect()
  const viewport = strip.getBoundingClientRect()
  if (item.left < viewport.left) {
    strip.scrollLeft += item.left - viewport.left
  } else if (item.right > viewport.right) {
    strip.scrollLeft += item.right - viewport.right
  }
}

function navigate(step: number) {
  const total = photos.value.length
  if (total < 2 || busy.value || selectedIndex.value < 0) return
  const index = (selectedIndex.value + step + total) % total
  void selectPhoto(photos.value[index]!.id)
}

function onViewerKey(event: KeyboardEvent) {
  if (!selected.value || busy.value || uploadOpen.value || event.altKey || event.ctrlKey || event.metaKey ||
    (event.target instanceof HTMLElement && event.target.closest('input, textarea, select, [contenteditable]'))) return
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
  event.preventDefault()
  navigate(event.key === 'ArrowLeft' ? -1 : 1)
}

function openUpload() {
  actionError.value = ''
  uploadOpen.value = true
}

async function closeUpload() {
  uploadOpen.value = false
  await nextTick()
  uploadButton.value?.focus()
}

async function onPhotoSaved(photoId: string) {
  emit('changed')
  await closeUpload()
  await loadPhotos(photoId)
  query.value = ''
  if (selectedId.value === photoId) {
    await nextTick()
    closeButton.value?.focus()
    revealActiveThumbnail()
  }
}

async function mutate(action: () => Promise<void>, fallback: string) {
  if (busy.value) return
  editing.value = true
  actionError.value = ''
  try {
    await action()
    if (!disposed) emit('changed')
  } catch (error) {
    if (!disposed) actionError.value = errorMessage(error, fallback)
  } finally {
    editing.value = false
  }
}

function addTag(personId: string) {
  const photo = selected.value
  if (!photo || photo.personIds.includes(personId)) return
  return mutate(async () => {
    await tagPhoto(personId, photo.id)
    if (!photo.personIds.includes(personId)) photo.personIds.push(personId)
  }, 'Не удалось отметить человека на фото')
}

function removeTag(personId: string) {
  const photo = selected.value
  if (!photo) return
  return mutate(async () => {
    await removePhotoTag(personId, photo.id)
    photo.personIds = photo.personIds.filter((id) => id !== personId)
  }, 'Не удалось снять отметку')
}

async function deletePhoto(photoId: string) {
  const index = photos.value.findIndex(photo => photo.id === photoId)
  if (index < 0 || busy.value) return
  if (!confirm('Удалить фотографию из фототеки и всех карточек людей?')) return
  let removed = false
  await mutate(async () => {
    await deleteTreePhoto(photoId)
    photos.value = photos.value.filter(photo => photo.id !== photoId)
    if (selectedId.value === photoId) {
      selectedId.value = photos.value[Math.min(index, photos.value.length - 1)]?.id ?? null
      query.value = ''
    }
    removed = true
  }, 'Не удалось удалить фотографию')
  if (!removed) return
  await nextTick()
  const active = carousel.value?.querySelector<HTMLButtonElement>('[aria-current="true"]')
  if (active) {
    revealActiveThumbnail()
    active.focus({ preventScroll: true })
  } else {
    uploadButton.value?.focus()
  }
}
</script>

<template>
  <dialog ref="dialog" class="photo-library"
    aria-labelledby="photo-library-title" @cancel.prevent="close" @keydown="onViewerKey"
  >
    <header class="library-header">
      <h2 id="photo-library-title" aria-live="polite">
        {{ selected ? `Фото ${selectedIndex + 1} из ${photos.length}` : 'Фототека дерева' }}
      </h2>
      <button ref="closeButton" type="button" class="library-close" autofocus :disabled="busy" @click="close"
        aria-label="Закрыть фототеку" title="Закрыть фототеку"
      >×</button>
    </header>

    <div class="library-viewer" :class="{ 'has-photo': selected }">
      <div class="viewer-main">
        <div class="selected-photo">
          <div v-if="loadError" class="viewer-status" role="alert">
            {{ loadError }}
            <button type="button" class="btn btn-ghost small" @click="loadPhotos()">Повторить</button>
          </div>
          <PhotoImage v-else-if="selected" :photo-id="selected.id" variant="content" alt="Выбранная фотография целиком">
            <span>Загрузка…</span>
            <template #error><span>Не удалось открыть фотографию</span></template>
          </PhotoImage>
          <span v-else>{{ loading ? 'Загрузка фотографий…' : 'В фототеке пока нет фотографий.' }}</span>
          <template v-if="photos.length > 1">
            <button type="button" class="carousel-arrow arrow-previous" aria-label="Предыдущая фотография"
              :disabled="busy" @click="navigate(-1)"
            >‹</button>
            <button type="button" class="carousel-arrow arrow-next" aria-label="Следующая фотография"
              :disabled="busy" @click="navigate(1)"
            >›</button>
          </template>
        </div>
        <nav class="carousel" aria-label="Карусель фотографий">
          <button ref="uploadButton" type="button" class="carousel-upload" aria-label="Загрузить фото"
            title="Загрузить фото" :disabled="busy" @click="openUpload"
          ><span aria-hidden="true">+</span></button>
          <ul ref="carousel" class="carousel-strip">
            <li v-for="(photo, index) in photos" :key="photo.id">
              <button type="button" class="photo-tile" :aria-label="`Показать фото ${index + 1}`"
                :aria-current="selectedId === photo.id ? 'true' : undefined"
                :disabled="busy" @click="selectPhoto(photo.id)"
              >
                <PhotoImage :photo-id="photo.id" variant="thumbnail" alt="">
                  <span>{{ index + 1 }}</span>
                  <template #error><span>{{ index + 1 }}</span></template>
                </PhotoImage>
              </button>
              <button type="button" class="tile-delete" :aria-label="`Удалить фото ${index + 1}`" title="Удалить фото"
                :disabled="busy" @click="deletePhoto(photo.id)"
              >
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                  stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"
                ><path d="M4 7h16M9 7V4h6v3m3 0-1 13H7L6 7m4 3v6m4-6v6" /></svg>
              </button>
            </li>
          </ul>
        </nav>
      </div>

        <section v-if="selected" class="photo-details" aria-labelledby="photo-people-title">
          <h3 id="photo-people-title">Люди на фотографии</h3>
          <p v-if="actionError" class="error" role="alert">{{ actionError }}</p>
          <ul v-if="selected.personIds.length" class="tag-list tagged-people">
            <li v-for="personId in selected.personIds" :key="personId">
              <span>{{ taggedName(personId) }}</span>
              <button type="button" class="btn btn-ghost small" :disabled="busy"
                :aria-label="'Снять отметку: ' + taggedName(personId)" @click="removeTag(personId)"
              >
                Снять отметку
              </button>
            </li>
          </ul>
          <p v-else class="hint">На фото пока никто не отмечен.</p>
          <div v-if="peopleError" class="error" role="alert">
            {{ peopleError }}
            <button type="button" class="btn btn-ghost small" @click="loadPeople">Повторить</button>
          </div>
          <p v-else-if="loadingPeople" class="hint">Загрузка людей…</p>
          <template v-else-if="people.length">
            <label class="tag-search">Добавить человека
              <input v-model="query" type="search" placeholder="Имя или фамилия" :disabled="busy" />
            </label>
            <ul v-if="candidates.length" class="tag-list candidates">
              <li v-for="person in candidates" :key="person.id">
                <span>{{ personName(person) }}</span>
                <button type="button" class="btn btn-ghost small" :disabled="busy"
                  :aria-label="'Отметить: ' + personName(person)" @click="addTag(person.id)"
                >
                  Отметить
                </button>
              </li>
            </ul>
            <p v-else class="hint">{{ query.trim() ? 'Никого не найдено.' : 'Все люди уже отмечены.' }}</p>
          </template>
          <p v-else class="hint">Сначала добавьте человека в дерево.</p>
        </section>
    </div>

    <PhotoUploadDialog
      v-if="uploadOpen"
      v-model:busy="uploadBusy"
      @close="closeUpload"
      @saved="onPhotoSaved"
    />
  </dialog>
</template>

<style scoped>
.photo-library {
  overflow: hidden;
  padding: 0;
  color: #1c1e21;
}
.photo-library[open] {
  position: fixed;
  inset: 0;
  display: grid;
  grid-template-rows: auto minmax(0, 1fr);
  width: 100vw;
  height: 100dvh;
  max-width: none;
  max-height: none;
  margin: 0;
  border: 0;
  border-radius: 0;
}
.photo-library::backdrop {
  background: rgba(20, 24, 30, 0.48);
}
.library-header {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr);
  align-items: center;
  gap: 10px;
  padding: 12px 18px;
  border-bottom: 1px solid #e3e6ea;
  background: #fff;
}
.library-header h2, .photo-details h3 {
  margin: 0;
  font-size: 17px;
}
.library-header h2 {
  grid-column: 2;
}
.library-close {
  justify-self: end;
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  padding: 0;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: #374151;
  font-size: 26px;
  line-height: 1;
  cursor: pointer;
}
.library-close:hover:not(:disabled) {
  background: #eef3f9;
}
.library-close:disabled {
  opacity: .5;
  cursor: default;
}
.library-viewer {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  min-width: 0;
  min-height: 0;
}
.library-viewer.has-photo {
  grid-template-columns: minmax(0, 1fr) minmax(280px, 360px);
}
.viewer-main {
  display: grid;
  grid-template-rows: minmax(0, 1fr) auto;
  min-width: 0;
  min-height: 0;
  background: #16191d;
}
.tag-list, .carousel-strip {
  padding: 0;
  margin: 0;
  list-style: none;
}
.photo-tile {
  display: grid;
  place-items: center;
  width: 100%;
  aspect-ratio: 1;
  padding: 0;
  overflow: hidden;
  border: 0;
  border-radius: var(--photo-corner-radius);
  background: #f7f8fa;
  color: #4b5563;
  font-size: 12px;
  text-align: center;
  cursor: pointer;
}
.photo-tile[aria-current="true"] {
  outline: 2px solid #3b6ea5;
  outline-offset: -2px;
}
.photo-tile:focus-visible {
  outline-offset: 2px;
}
.photo-tile :deep(img) {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.selected-photo {
  position: relative;
  display: grid;
  place-items: center;
  min-width: 0;
  min-height: 0;
  padding: clamp(8px, 2vw, 24px);
  overflow: hidden;
  color: #e3e6ea;
  font-size: 13px;
}
.selected-photo :deep(img) {
  display: block;
  width: 100%;
  height: 100%;
  min-height: 0;
  object-fit: contain;
}
.carousel {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-top: 1px solid #34383e;
}
.carousel-strip {
  display: flex;
  gap: 8px;
  min-width: 0;
  padding: 4px 2px;
  overflow-x: auto;
}
.carousel-strip li {
  position: relative;
  flex: 0 0 58px;
}
.carousel-upload {
  width: 58px;
  height: 58px;
  padding: 0;
  border: 1px dashed #8298b0;
  border-radius: var(--photo-corner-radius);
  background: #233346;
  color: #fff;
  font-size: 30px;
  line-height: 1;
  cursor: pointer;
}
.carousel-upload:hover:not(:disabled) {
  background: #314a66;
}
.tile-delete {
  position: absolute;
  top: 3px;
  right: 3px;
  display: grid;
  place-items: center;
  width: 25px;
  height: 25px;
  padding: 0;
  border: 0;
  border-radius: 5px;
  background: #111827dd;
  color: #fff;
  cursor: pointer;
}
.tile-delete:hover:not(:disabled) {
  background: #9c2b23;
}
.carousel-arrow {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 36px;
  height: 36px;
  padding: 0;
  border: 1px solid #62676f;
  border-radius: 8px;
  background: #16191ddd;
  color: #fff;
  font-size: 24px;
  cursor: pointer;
}
.arrow-previous { left: 12px; }
.arrow-next { right: 12px; }
.carousel-arrow:disabled, .carousel-upload:disabled, .tile-delete:disabled {
  cursor: default;
  opacity: .4;
}
.viewer-status {
  display: grid;
  justify-items: center;
  gap: 8px;
}
.photo-details {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-width: 0;
  min-height: 0;
  overflow: hidden;
  padding: 18px;
  border-left: 1px solid #e3e6ea;
}
.photo-details h3 {
  font-size: 14px;
}
.tagged-people {
  max-height: 30vh;
  overflow: auto;
}
.tag-list li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 6px 0;
  border-bottom: 1px solid #e3e6ea;
  font-size: 13px;
}
.tag-list li span {
  overflow-wrap: anywhere;
}
.tag-list li button {
  flex-shrink: 0;
}
.candidates {
  flex: 1 1 0;
  min-height: 0;
  overflow: auto;
}
.tag-search {
  display: grid;
  gap: 4px;
  font-size: 13px;
  color: #4b5563;
}
.tag-search input {
  width: 100%;
  min-width: 0;
  padding: 7px 8px;
  border: 1px solid #d6dbe3;
  border-radius: 6px;
  font: inherit;
}
.hint, .error {
  margin: 0;
  color: #6b7280;
  font-size: 13px;
}
.error {
  color: #b42318;
}
@media (max-width: 650px) {
  .library-header {
    grid-template-columns: minmax(0, 1fr) auto;
  }
  .library-header h2 {
    grid-column: 1;
  }
  .library-viewer.has-photo {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: minmax(0, 1.15fr) minmax(0, 1fr);
  }
  .photo-details {
    padding: 10px 12px;
    border-left: 0;
    border-top: 1px solid #e3e6ea;
  }
  .photo-details { overflow-y: auto; overscroll-behavior: contain; }
  .photo-details > * { flex: 0 0 auto; }
  .tagged-people { max-height: 18dvh; }
  .candidates { overflow: visible; }
  .library-close, .carousel-arrow { width: 44px; height: 44px; }
  .tag-search input { font-size: 16px; }
  .carousel-strip li { flex-basis: 48px; }
  .carousel-upload { width: 48px; height: 48px; }
}
</style>
