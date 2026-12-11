<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  createPerson,
  deletePerson,
  deleteRelationship,
  getPerson,
  getRelatives,
  listRelationships,
  updatePerson,
} from '../api'
import { errorMessage } from '../api/errors'
import type { Gender, Person, PersonInput, Relatives, Relationship, RelationshipType } from '../types/domain'
import PersonDateFields from './PersonDateFields.vue'
import { parseDate, splitDate } from '../utils/personDate'
import PhotoGallery from './PhotoGallery.vue'
import RelationAddDialog from './RelationAddDialog.vue'

const props = defineProps<{ personId: string | null }>()
const emit = defineEmits<{ close: [changed: boolean] }>()

const dialog = ref<HTMLDialogElement>()
const currentId = ref<string | null>(props.personId)
const loading = ref(true)
const saving = ref(false)
const photoBusy = ref(false)
const relationBusy = ref(false)
const busy = computed(() => saving.value || photoBusy.value || relationBusy.value)
const changed = ref(false)
const loadError = ref('')
const actionError = ref('')

const emptyForm = (): Omit<PersonInput, 'gender' | 'birthDate' | 'deathDate'> & { gender: Gender | null } => ({
  firstName: '',
  lastName: '',
  middleName: '',
  maidenName: '',
  gender: 'MALE' as Gender,
  birthPlace: '',
  deathPlace: '',
  notes: '',
})

const form = reactive(emptyForm())
const birthDate = ref(splitDate())
const deathDate = ref(splitDate())

const relatives = ref<Relatives>({ parents: [], children: [], spouses: [], siblings: [] })
const relationshipRecords = ref<Relationship[]>([])
const relationDialogOpen = ref(false)

interface RelationRow { person: Person; type: RelationshipType; label: string }

const relationRows = computed<RelationRow[]>(() => [
  ...relatives.value.parents.map((person) => ({ person, type: 'PARENT_CHILD' as const, label: 'Родитель' })),
  ...relatives.value.children.map((person) => ({ person, type: 'PARENT_CHILD' as const, label: 'Ребёнок' })),
  ...relatives.value.spouses.map((person) => ({ person, type: 'SPOUSE' as const, label: 'Супруг(а)' })),
  ...relatives.value.siblings.map((person) => ({ person, type: 'SIBLING' as const, label: 'Брат/сестра' })),
])

const isCreating = computed(() => currentId.value === null)
const title = computed(() =>
  isCreating.value ? 'Новый человек' : `${form.lastName} ${form.firstName}`.trim() || 'Человек',
)

function applyPerson(person: Person) {
  birthDate.value = splitDate(person.birthDate)
  deathDate.value = splitDate(person.deathDate)
  Object.assign(form, {
    firstName: person.firstName,
    lastName: person.lastName,
    middleName: person.middleName ?? '',
    maidenName: person.maidenName ?? '',
    gender: person.gender,
    birthDateApprox: person.birthDateApprox,
    birthPlace: person.birthPlace ?? '',
    deathDateApprox: person.deathDateApprox,
    deathPlace: person.deathPlace ?? '',
    notes: person.notes ?? '',
  })
}

async function refreshRelatives() {
  if (!currentId.value) return
  const [nextRelatives, nextRelationships] = await Promise.all([
    getRelatives(currentId.value),
    listRelationships(currentId.value),
  ])
  relatives.value = nextRelatives
  relationshipRecords.value = nextRelationships
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    if (currentId.value) {
      applyPerson(await getPerson(currentId.value))
      await refreshRelatives()
    }
  } catch (error) {
    loadError.value = errorMessage(error, 'Не удалось загрузить карточку')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  dialog.value?.showModal()
  void load()
})

function findRelationship(type: RelationshipType, relatedId: string) {
  return relationshipRecords.value.find(
    (r) =>
      r.type === type &&
      ((r.personAId === currentId.value && r.personBId === relatedId) ||
        (r.personBId === currentId.value && r.personAId === relatedId)),
  )
}

async function removeRelationship(type: RelationshipType, related: Person, label: string) {
  const rec = findRelationship(type, related.id)
  if (!rec) return
  if (!confirm(`Удалить связь «${label}» с ${related.lastName} ${related.firstName}?`)) return
  actionError.value = ''
  saving.value = true
  try {
    await deleteRelationship(rec.id)
    changed.value = true
    await refreshRelatives()
  } catch (error) {
    actionError.value = errorMessage(error, 'Не удалось удалить связь')
  } finally {
    saving.value = false
  }
}

function openRelationDialog() {
  actionError.value = ''
  relationDialogOpen.value = true
}

async function onRelationAdded() {
  relationDialogOpen.value = false
  changed.value = true
  try {
    await refreshRelatives()
  } catch (error) {
    actionError.value = errorMessage(error, 'Не удалось обновить список родственников')
  }
}

function toInput(gender: Gender, parsedBirthDate: string | undefined, parsedDeathDate: string | undefined): PersonInput {
  return {
    firstName: form.firstName.trim(),
    lastName: form.lastName.trim(),
    middleName: form.middleName?.trim() || undefined,
    maidenName: form.maidenName?.trim() || undefined,
    gender,
    birthDate: parsedBirthDate,
    birthDateApprox: form.birthDateApprox,
    birthPlace: form.birthPlace?.trim() || undefined,
    deathDate: parsedDeathDate,
    deathDateApprox: form.deathDateApprox,
    deathPlace: form.deathPlace?.trim() || undefined,
    notes: form.notes?.trim() || undefined,
  }
}

async function save() {
  actionError.value = ''
  if (!form.firstName.trim() || !form.lastName.trim() || !form.gender) {
    actionError.value = 'Укажите фамилию, имя и пол.'
    return
  }
  const parsedBirthDate = parseDate(birthDate.value)
  if (parsedBirthDate === null) {
    actionError.value = 'Укажите корректные день, месяц и год рождения или оставьте все три поля пустыми.'
    return
  }
  const parsedDeathDate = parseDate(deathDate.value)
  if (parsedDeathDate === null) {
    actionError.value = 'Укажите корректные день, месяц и год смерти или оставьте все три поля пустыми.'
    return
  }
  const input = toInput(form.gender, parsedBirthDate, parsedDeathDate)
  saving.value = true
  try {
    if (isCreating.value) {
      const created = await createPerson(input)
      currentId.value = created.id
      changed.value = true
      await refreshRelatives()
    } else {
      await updatePerson(currentId.value!, input)
      changed.value = true
    }
  } catch (error) {
    actionError.value = errorMessage(error, 'Не удалось сохранить карточку')
  } finally {
    saving.value = false
  }
}

async function removePerson() {
  if (!currentId.value) return
  if (!confirm(`Удалить ${form.lastName} ${form.firstName} из дерева вместе со всеми связями?`)) return
  saving.value = true
  actionError.value = ''
  try {
    await deletePerson(currentId.value)
    emit('close', true)
  } catch (error) {
    actionError.value = errorMessage(error, 'Не удалось удалить человека')
  } finally {
    saving.value = false
  }
}

function close() {
  if (busy.value) return
  emit('close', changed.value)
}
</script>

<template>
  <dialog ref="dialog" class="overlay" aria-labelledby="person-title" @cancel.prevent="close" @click.self="close">
    <div class="modal">
      <header class="modal-header">
        <h2 id="person-title">{{ title }}</h2>
        <button type="button" class="icon-btn" autofocus aria-label="Закрыть карточку" :disabled="busy" @click="close">×</button>
      </header>

      <div v-if="loading" class="loading">Загрузка…</div>
      <div v-else-if="loadError" class="loading" role="alert">
        <p>{{ loadError }}</p>
        <button type="button" class="btn btn-ghost" @click="load">Повторить</button>
      </div>

      <div v-else class="modal-body">
        <section class="fields">
          <div class="grid">
            <label>Фамилия *<input v-model="form.lastName" type="text" /></label>
            <label>Имя *<input v-model="form.firstName" type="text" /></label>
            <label>Отчество<input v-model="form.middleName" type="text" /></label>
            <label v-if="form.gender === 'FEMALE'">Девичья фамилия<input v-model="form.maidenName" type="text" /></label>
            <label>Пол
              <select v-model="form.gender">
                <option :value="null" disabled>Укажите пол</option>
                <option value="MALE">Мужской</option>
                <option value="FEMALE">Женский</option>
              </select>
            </label>
            <PersonDateFields v-model="birthDate" label="Дата рождения" />
            <label>Место рождения<input v-model="form.birthPlace" type="text" /></label>
            <PersonDateFields v-model="deathDate" label="Дата смерти" />
            <label>Место смерти<input v-model="form.deathPlace" type="text" /></label>
          </div>
          <label class="notes">Заметки<textarea v-model="form.notes" rows="2"></textarea></label>
        </section>

        <section v-if="isCreating" class="section hint-section">
          <p class="hint">Фотографии и родственные связи можно добавить после сохранения.</p>
        </section>

        <section v-if="currentId" class="section">
          <h3>Фотографии</h3>
          <PhotoGallery :key="currentId" v-model:busy="photoBusy" :person-id="currentId" :disabled="saving || relationBusy" @changed="changed = true" />
        </section>

        <section v-if="!isCreating" class="section">
          <div class="section-header">
            <h3>Родственные связи</h3>
            <button type="button" class="btn btn-ghost small" :disabled="busy" @click="openRelationDialog">Добавить связь</button>
          </div>

          <RelationAddDialog
            v-if="relationDialogOpen && currentId"
            v-model:busy="relationBusy"
            :person-id="currentId"
            @added="onRelationAdded"
            @person-created="changed = true"
            @cancel="relationDialogOpen = false"
          />

          <table v-if="relationRows.length" class="relations-table">
            <thead>
              <tr>
                <th>Человек</th>
                <th>Связь</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in relationRows" :key="row.type + row.label + row.person.id">
                <td>{{ row.person.lastName }} {{ row.person.firstName }}</td>
                <td>{{ row.label }}</td>
                <td class="remove-cell">
                  <button type="button" class="remove" :disabled="busy" @click="removeRelationship(row.type, row.person, row.label)">✕</button>
                </td>
              </tr>
            </tbody>
          </table>
          <p v-else class="hint">Родственных связей пока нет.</p>
        </section>
      </div>

      <p v-if="actionError" class="action-error" role="alert">{{ actionError }}</p>
      <footer class="modal-footer">
        <button v-if="!isCreating && !loadError && !loading" type="button" class="btn btn-danger" :disabled="busy" @click="removePerson">Удалить человека</button>
        <div class="spacer"></div>
        <button type="button" class="btn btn-ghost footer-close" :disabled="busy" @click="close">Закрыть</button>
        <button type="button" class="btn" :disabled="busy || loading || !!loadError" @click="save">
          {{ isCreating ? 'Создать' : 'Сохранить' }}
        </button>
      </footer>
    </div>
  </dialog>
</template>

<style scoped>
.action-error {
  margin: 0;
  padding: 8px 16px;
  color: #b42318;
}
.overlay[open] {
  margin: 0;
  padding: 0;
  border: 0;
  width: 100%;
  height: 100%;
  max-width: none;
  max-height: none;
  color: inherit;
  position: fixed;
  inset: 0;
  background: transparent;
  display: flex;
  align-items: center;
  justify-content: center;
}
.overlay::backdrop { background: rgba(20, 24, 30, 0.45); }
.modal {
  width: min(560px, 92vw);
  max-height: 88vh;
  background: #fff;
  border-radius: 12px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  box-shadow: 0 10px 40px rgba(0, 0, 0, 0.25);
}
.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 18px;
  border-bottom: 1px solid #eee;
}
.modal-header h2 {
  font-size: 17px;
  margin: 0;
}
.icon-btn {
  border: none;
  background: none;
  font-size: 20px;
  line-height: 1;
  cursor: pointer;
  color: #6b7280;
}
.modal-body {
  padding: 16px 18px;
  overflow-y: auto;
}
.loading {
  padding: 40px;
  text-align: center;
  color: #6b7280;
}
.grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px 12px;
}
label {
  display: flex;
  flex-direction: column;
  font-size: 12px;
  color: #4b5563;
  gap: 4px;
}
.notes {
  margin-top: 10px;
}
input,
select,
textarea {
  font: inherit;
  padding: 6px 8px;
  border: 1px solid #d6dbe3;
  border-radius: 6px;
}
.section {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid #eee;
}
.section h3 {
  font-size: 14px;
  margin: 0 0 10px;
}
.hint {
  font-size: 12px;
  color: #6b7280;
  margin: 0;
}
.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}
.section-header h3 {
  margin: 0;
}
.relations-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}
.relations-table th {
  text-align: left;
  font-size: 11px;
  font-weight: 600;
  color: #6b7280;
  padding: 0 0 6px;
  border-bottom: 1px solid #eee;
}
.relations-table td {
  padding: 6px 0;
  border-bottom: 1px solid #f3f4f6;
}
.relations-table td:nth-child(2) {
  color: #4b5563;
}
.remove-cell {
  text-align: right;
  width: 24px;
}
.remove {
  border: none;
  background: none;
  color: #b64545;
  cursor: pointer;
  font-size: 13px;
}
.modal-footer {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 18px;
  border-top: 1px solid #eee;
}
.spacer {
  flex: 1;
}
@media (max-width: 600px) {
  .modal { width: 100%; height: 100%; max-height: 100dvh; border-radius: 0; }
  .modal-header, .modal-footer { flex: 0 0 auto; padding: 8px 16px; }
  .modal-header h2, .relations-table td { overflow-wrap: anywhere; }
  .icon-btn, .remove { min-width: 44px; min-height: 44px; }
  .modal-body { flex: 1; min-height: 0; padding: 16px; overscroll-behavior: contain; }
  .grid { grid-template-columns: minmax(0, 1fr); gap: 12px; }
  input, select, textarea { min-width: 0; font-size: 16px; min-height: 44px; }
  .modal-footer { padding-bottom: max(8px, env(safe-area-inset-bottom)); }
  .modal-footer .btn { min-height: 44px; }
  .footer-close { display: none; }
}
</style>
