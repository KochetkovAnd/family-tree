<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { createPerson, createRelationship, listPersons } from '../api'
import { errorMessage } from '../api/errors'
import type { Gender, Person, RelationshipType } from '../types/domain'

type RelationKind = 'PARENT' | 'CHILD' | 'SPOUSE' | 'SIBLING'

const props = defineProps<{ personId: string }>()
const emit = defineEmits<{ added: []; cancel: []; personCreated: [] }>()
const saving = defineModel<boolean>('busy', { required: true })
const dialog = ref<HTMLDialogElement | null>(null)

onMounted(() => dialog.value?.showModal())

const kindOptions: { value: RelationKind; label: string }[] = [
  { value: 'PARENT', label: 'Родитель' },
  { value: 'CHILD', label: 'Ребёнок' },
  { value: 'SPOUSE', label: 'Супруг(а)' },
  { value: 'SIBLING', label: 'Брат/сестра' },
]
// Most adds to a fresh tree are new children, so that's the default kind.
const kind = ref<RelationKind>('CHILD')

const mode = ref<'existing' | 'new'>('existing')

const query = ref('')
const results = ref<Person[]>([])
const selected = ref<Person | null>(null)
const searchError = ref('')
const searching = ref(false)
watch(
  [query, mode],
  ([q, currentMode], _, onCleanup) => {
    if (currentMode !== 'existing') return
    if (selected.value && q !== `${selected.value.lastName} ${selected.value.firstName}`) {
      selected.value = null
    }
    const request = new AbortController()
    searchError.value = ''
    searching.value = true
    results.value = []
    const searchTimer = setTimeout(async () => {
      try {
        const found = await listPersons(q, request.signal)
        if (!request.signal.aborted) results.value = found.filter((p) => p.id !== props.personId)
      } catch (error) {
        if (!request.signal.aborted) searchError.value = errorMessage(error, 'Не удалось найти людей')
      } finally {
        if (!request.signal.aborted) searching.value = false
      }
    }, 200)
    onCleanup(() => {
      clearTimeout(searchTimer)
      request.abort()
    })
  },
  { immediate: true },
)

const newLastName = ref('')
const newFirstName = ref('')
const newMiddleName = ref('')
const newGender = ref<Gender>('MALE')

const submitError = ref('')

// Drives both the submit button's label and its enabled state, so picking a
// person (or filling in a new one) is immediately obvious without having to
// scan the list above for which row is highlighted.
const readyLabel = computed(() => {
  if (mode.value === 'existing') {
    return selected.value ? `${selected.value.lastName} ${selected.value.firstName}` : null
  }
  const lastName = newLastName.value.trim()
  const firstName = newFirstName.value.trim()
  return lastName && firstName ? `${lastName} ${firstName}` : null
})
const canSubmit = computed(() => readyLabel.value !== null)

function relationTypeOf(kind: RelationKind): RelationshipType {
  return kind === 'SPOUSE' ? 'SPOUSE' : kind === 'SIBLING' ? 'SIBLING' : 'PARENT_CHILD'
}

// Direction follows from which button the user clicked, not from the picked person.
function participantsFor(kind: RelationKind, currentId: string, otherId: string): [string, string] {
  if (kind === 'PARENT') return [otherId, currentId] // otherId is the parent
  if (kind === 'CHILD') return [currentId, otherId]
  return [currentId, otherId] // SPOUSE / SIBLING: order doesn't carry meaning
}

async function submit() {
  if (saving.value || !canSubmit.value) return
  const relationKind = kind.value
  saving.value = true
  submitError.value = ''
  try {
    let otherId: string
    if (mode.value === 'existing') {
      if (!selected.value) return
      otherId = selected.value.id
    } else {
      if (!newLastName.value.trim() || !newFirstName.value.trim()) return
      const created = await createPerson({
        lastName: newLastName.value.trim(),
        firstName: newFirstName.value.trim(),
        middleName: newMiddleName.value.trim() || undefined,
        gender: newGender.value,
      })
      otherId = created.id
      emit('personCreated')
      // Reuse the saved person if the connection must be retried.
      selected.value = created
      query.value = `${created.lastName} ${created.firstName}`
      mode.value = 'existing'
    }

    const [personAId, personBId] = participantsFor(relationKind, props.personId, otherId)
    await createRelationship({
      type: relationTypeOf(relationKind),
      personAId,
      personBId,
      ...(relationKind === 'SPOUSE' ? { status: 'MARRIED' as const } : {}),
    })
    dialog.value?.close()
    emit('added')
  } catch (error) {
    submitError.value = errorMessage(error, 'Не удалось добавить связь')
  } finally {
    saving.value = false
  }
}

function cancel() {
  if (saving.value) return
  dialog.value?.close()
  emit('cancel')
}
</script>

<template>
  <dialog ref="dialog" class="relation-dialog" aria-labelledby="relation-dialog-title" @cancel.prevent="cancel">
    <form class="relation-form" :aria-busy="saving" @submit.prevent="submit">
      <h3 id="relation-dialog-title">Добавить родственную связь</h3>
      <label>
        Тип связи
        <select v-model="kind" :disabled="saving" autofocus>
          <option v-for="opt in kindOptions" :key="opt.value" :value="opt.value">{{ opt.label }}</option>
        </select>
      </label>

      <div class="mode-switch" role="group" aria-label="Кого добавить">
        <button type="button" class="btn small" :class="{ 'btn-ghost': mode !== 'existing' }"
          :aria-pressed="mode === 'existing'" :disabled="saving" @click="mode = 'existing'">Существующий человек</button>
        <button type="button" class="btn small" :class="{ 'btn-ghost': mode !== 'new' }"
          :aria-pressed="mode === 'new'" :disabled="saving" @click="mode = 'new'">Новый человек</button>
      </div>

      <div v-if="mode === 'existing'" class="existing">
        <label>Имя или фамилия
          <input v-model="query" type="search" :disabled="saving" @keydown.enter.prevent />
        </label>
        <ul v-if="results.length" class="results">
          <li v-for="p in results" :key="p.id">
            <button type="button" class="person-option" :aria-pressed="selected?.id === p.id"
              :disabled="saving" @click="selected = p"
            >
              {{ p.lastName }} {{ p.firstName }} {{ p.middleName }}
            </button>
          </li>
        </ul>
        <p v-else-if="searchError" class="hint" role="alert">{{ searchError }}</p>
        <p v-else-if="searching" class="hint">Поиск…</p>
        <p v-else class="hint">Никого не найдено — можно создать нового.</p>
      </div>

      <div v-else class="new-person">
        <label>Фамилия<input v-model="newLastName" type="text" required :disabled="saving" /></label>
        <label>Имя<input v-model="newFirstName" type="text" required :disabled="saving" /></label>
        <label>Отчество<input v-model="newMiddleName" type="text" :disabled="saving" /></label>
        <label>Пол
          <select v-model="newGender" :disabled="saving">
            <option value="MALE">Мужской</option>
            <option value="FEMALE">Женский</option>
          </select>
        </label>
      </div>

      <p v-if="submitError" class="error" role="alert">{{ submitError }}</p>
      <div class="actions">
        <button type="button" class="btn btn-ghost" :disabled="saving" @click="cancel">Отмена</button>
        <button type="submit" class="btn" :disabled="saving || !canSubmit">
          {{ saving ? 'Добавляем…' : readyLabel ? `Добавить: ${readyLabel}` : 'Добавить связь' }}
        </button>
      </div>
    </form>
  </dialog>
</template>

<style scoped>
.relation-dialog {
  width: min(500px, calc(100vw - 24px));
  max-height: calc(100dvh - 24px);
  overflow: auto;
  padding: 18px;
  border: 1px solid #d6dbe3;
  border-radius: 12px;
  color: #1c1e21;
}
.relation-dialog::backdrop {
  background: rgba(20, 24, 30, 0.48);
}
.relation-form, .new-person, .existing {
  display: grid;
  gap: 10px;
}
.relation-form h3, .relation-form p {
  margin: 0;
}
.relation-form label {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  color: #4b5563;
}
.relation-form input, .relation-form select {
  min-width: 0;
  width: 100%;
  padding: 6px 8px;
  border: 1px solid #d6dbe3;
  border-radius: 6px;
  font-size: 13px;
}
.mode-switch {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.mode-switch button {
  flex: 1 1 140px;
}
.results {
  list-style: none;
  margin: 0;
  padding: 0;
  max-height: 180px;
  overflow-y: auto;
  border: 1px solid #e3e6ea;
  border-radius: 6px;
}
.person-option {
  width: 100%;
  padding: 6px 8px;
  border: 0;
  background: transparent;
  color: inherit;
  text-align: left;
  font-size: 13px;
  cursor: pointer;
}
.person-option:hover,
.person-option[aria-pressed="true"] {
  background: #e8f0fa;
}
.hint {
  font-size: 12px;
  color: #6b7280;
}
.error {
  color: #b42318;
  font-size: 13px;
}
.actions {
  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 4px;
}
</style>
