<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { TreeNode } from '../types/domain'

const props = defineProps<{ people: TreeNode[] }>()
const emit = defineEmits<{ choose: [id: string]; close: [] }>()
const dialog = ref<HTMLDialogElement>()
const query = ref('')
const normalize = (text: string) => text.toLocaleLowerCase('ru').replaceAll('ё', 'е')
const matches = computed(() => {
  const words = normalize(query.value.trim()).split(/\s+/)
  return props.people.filter(person => {
    const name = normalize([person.lastName, person.firstName, person.middleName].join(' '))
    return words.every(word => name.includes(word))
  })
})
onMounted(() => dialog.value?.showModal())
</script>

<template>
  <dialog ref="dialog" aria-labelledby="finder-title" @close="emit('close')">
    <header>
      <h2 id="finder-title">Найти человека</h2>
      <button type="button" class="dismiss" aria-label="Закрыть поиск" @click="dialog?.close()">×</button>
    </header>
    <input v-model="query" autofocus type="search" aria-label="Поиск по имени" placeholder="Фамилия, имя или отчество" />
    <ul v-if="matches.length">
      <li v-for="person in matches" :key="person.id">
        <button type="button" @click="emit('choose', person.id)">
          {{ person.lastName }} {{ person.firstName }} {{ person.middleName }}
          <small v-if="person.birthDate">{{ person.birthDate.split('-').slice(0, -2).join('-') }} г. р.</small>
        </button>
      </li>
    </ul>
    <p v-else>Никого не найдено</p>
  </dialog>
</template>

<style scoped>
dialog { width: min(420px, calc(100% - 24px)); padding: 16px; border: 1px solid #d6dbe3; border-radius: 12px; color: inherit; }
dialog[open] { display: flex; flex-direction: column; gap: 10px; max-height: 80dvh; }
dialog::backdrop { background: rgb(20 24 30 / 45%); }
header { display: flex; align-items: center; justify-content: space-between; }
h2, p { margin: 0; font-size: 16px; }
input { width: 100%; padding: 10px; border: 1px solid #b8c5d3; border-radius: 7px; font: inherit; }
button { background: white; color: inherit; border: 0; font: inherit; cursor: pointer; }
.dismiss { width: 44px; height: 44px; font-size: 24px; }
ul { overflow-y: auto; overscroll-behavior: contain; list-style: none; margin: 0; padding: 0; }
li button { width: 100%; min-height: 44px; padding: 8px; border-bottom: 1px solid #e3e6ea; text-align: left; overflow-wrap: anywhere; }
li button:hover, li button:focus-visible { background: #eef3f9; }
small { display: block; color: #4b5563; }
</style>
