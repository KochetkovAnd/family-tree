<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { createTree, findTreesByUser, type FamilyTreeSummary } from '../api/familyTree'
import { selectTree } from '../state/selectedTree'
import { session, clearSession } from '../auth/authState'
import { errorMessage } from '../api/errors'

const trees = ref<FamilyTreeSummary[]>([])
const loading = ref(true)
const error = ref('')
const createDialog = ref<HTMLDialogElement | null>(null)
const treeName = ref('')
const creating = ref(false)
const createError = ref('')

async function load() {
  loading.value = true
  error.value = ''
  try {
    trees.value = await findTreesByUser(session.value!.userId)
  } catch (e) {
    error.value = errorMessage(e, 'Не удалось загрузить список деревьев')
  } finally {
    loading.value = false
  }
}

onMounted(load)

function pick(tree: FamilyTreeSummary) {
  selectTree(tree)
}

function openCreate() {
  treeName.value = ''
  createError.value = ''
  createDialog.value?.showModal()
}

function closeCreate() {
  if (!creating.value) createDialog.value?.close()
}

async function submitTree() {
  const name = treeName.value.trim()
  if (!name || creating.value) return
  creating.value = true
  createError.value = ''
  try {
    const tree = await createTree(name)
    if (!session.value) return
    createDialog.value?.close()
    pick(tree)
  } catch (failure) {
    createError.value = errorMessage(failure, 'Не удалось создать дерево')
  } finally {
    creating.value = false
  }
}
</script>

<template>
  <div class="select-page">
    <div class="select-card">
      <header class="select-header">
        <h1>Выбор дерева</h1>
        <span v-if="session" class="user-name">{{ session.displayName }}</span>
      </header>

      <p v-if="loading" class="status">Загрузка…</p>
      <div v-else-if="error" class="status">
        <p class="error">{{ error }}</p>
        <button class="btn btn-ghost" @click="load">Повторить</button>
      </div>
      <p v-else-if="trees.length === 0" class="status">
        У вас пока нет доступных деревьев.
      </p>
      <ul v-else class="tree-list">
        <li v-for="tree in trees" :key="tree.id">
          <button class="tree-item" @click="pick(tree)">{{ tree.name }}</button>
        </li>
      </ul>

      <div class="select-actions">
        <button type="button" class="btn" @click="openCreate">Создать дерево</button>
        <button type="button" class="btn btn-ghost" @click="clearSession">Выйти</button>
      </div>
    </div>

    <dialog ref="createDialog" class="create-dialog" aria-labelledby="create-tree-title" @cancel.prevent="closeCreate">
      <form class="create-form" :aria-busy="creating" @submit.prevent="submitTree">
        <h2 id="create-tree-title">Создать дерево</h2>
        <label>Название дерева
          <input v-model="treeName" type="text" required maxlength="255" autofocus :disabled="creating" />
        </label>
        <p v-if="createError" class="error" role="alert">{{ createError }}</p>
        <div class="dialog-actions">
          <button type="button" class="btn btn-ghost" :disabled="creating" @click="closeCreate">Отмена</button>
          <button type="submit" class="btn" :disabled="creating || !treeName.trim()">
            {{ creating ? 'Создаём…' : 'Создать' }}
          </button>
        </div>
      </form>
    </dialog>
  </div>
</template>

<style scoped>
.select-page {
  min-height: 100vh;
  min-height: 100dvh;
  padding: 12px 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f7f8fa;
}
.select-card {
  width: min(420px, 90vw);
  background: #fff;
  border-radius: 12px;
  padding: 28px 24px;
  box-shadow: 0 10px 40px rgba(0, 0, 0, 0.12);
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.select-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}
.select-header h1 {
  font-size: 18px;
  margin: 0;
}
.user-name {
  font-size: 13px;
  color: #6b7280;
}
.status {
  margin: 0;
  color: #6b7280;
  font-size: 13px;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
}
.error {
  margin: 0;
  color: #b64545;
}
.tree-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 45vh;
  overflow: auto;
}
.tree-item {
  width: 100%;
  text-align: left;
  padding: 12px 14px;
  border: 1px solid #d6dbe3;
  border-radius: 8px;
  background: #fff;
  font: inherit;
  font-size: 14px;
  cursor: pointer;
  overflow-wrap: anywhere;
}
.tree-item:hover {
  background: #eef3f9;
  border-color: #3b6ea5;
}
.select-actions, .dialog-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.select-actions {
  justify-content: space-between;
}
.dialog-actions {
  justify-content: flex-end;
}
.create-dialog {
  width: min(420px, calc(100vw - 24px));
  padding: 18px;
  border: 1px solid #d6dbe3;
  border-radius: 12px;
  color: #1c1e21;
}
.create-dialog::backdrop {
  background: rgba(20, 24, 30, 0.48);
}
.create-form {
  display: grid;
  gap: 12px;
}
.create-form h2 {
  margin: 0;
  font-size: 17px;
}
.create-form label {
  display: grid;
  gap: 4px;
  color: #4b5563;
  font-size: 13px;
}
.create-form input {
  min-width: 0;
  padding: 7px 8px;
  border: 1px solid #d6dbe3;
  border-radius: 6px;
  font: inherit;
}
</style>
