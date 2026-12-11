<script setup lang="ts">
import { onMounted, ref, shallowRef } from 'vue'
import { VueFlow, useVueFlow, MarkerType, type Edge, type Node } from '@vue-flow/core'
import { Background } from '@vue-flow/background'
import { Controls } from '@vue-flow/controls'
import { getTree } from '../api'
import { errorMessage } from '../api/errors'
import type { TreeGraph, TreeNode } from '../types/domain'
import { layoutTree, type EdgeKind } from '../composables/useTreeLayout'
import { surnameKey } from '../utils/surname'
import { session, clearSession } from '../auth/authState'
import { selectedTree, clearSelectedTree } from '../state/selectedTree'
import PersonNode from './PersonNode.vue'
import PersonFinder from './PersonFinder.vue'
import UnionNode from './UnionNode.vue'
import PersonEditModal from './PersonEditModal.vue'
import TreePhotoLibrary from './TreePhotoLibrary.vue'

const { fitView, getViewport, getNodes } = useVueFlow()

let initializedView = false
const nodes = ref<Node[]>([])
const edges = ref<Edge[]>([])
const people = shallowRef<TreeNode[]>([])
const finderOpen = ref(false)
const menuOpen = ref(false)
const menuButton = ref<HTMLButtonElement>()
const loading = ref(true)
const loadError = ref('')
const openPersonId = ref<string | null>(null)
const creatingNew = ref(false)
const photoLibraryOpen = ref(false)
const photosChanged = ref(false)
// Grouped by surnameKey so gendered forms of the same family name (Иванов /
// Иванова) show up as one selectable entry instead of splitting the family.
const lastNameGroups = ref<{ key: string; label: string }[]>([])
const highlightedKey = ref('')

const edgeStyle: Record<EdgeKind, { stroke: string; dash?: string; arrow?: boolean }> = {
  'parent-union': { stroke: '#3b6ea5' },
  'union-child': { stroke: '#3b6ea5', arrow: true },
  spouse: { stroke: '#b5548a' },
  sibling: { stroke: '#9aa3af', dash: '3 4' },
}

async function loadTree() {
  loading.value = true
  loadError.value = ''
  try {
    applyGraph(await getTree())
  } catch (error) {
    initializedView = false
    loadError.value = errorMessage(error, 'Не удалось загрузить дерево')
  } finally {
    loading.value = false
  }
}

function applyGraph(graph: TreeGraph) {
  if (!graph.nodes.length) initializedView = false
  people.value = graph.nodes
  const laidOut = layoutTree(graph)

  const personNodes = laidOut.nodes.map((n) => ({
    id: n.id,
    type: 'person',
    position: n.position,
    data: n.data,
    draggable: true,
  }))
  const unionNodes = laidOut.unions.map((u) => ({
    id: u.id,
    type: 'union',
    position: u.position,
    data: {},
    draggable: false,
    selectable: false,
  }))
  nodes.value = [...personNodes, ...unionNodes] as unknown as Node[]

  const variantsByKey = new Map<string, Set<string>>()
  laidOut.nodes.forEach((n) => {
    const key = surnameKey(n.data.lastName)
    if (!variantsByKey.has(key)) variantsByKey.set(key, new Set())
    variantsByKey.get(key)!.add(n.data.lastName)
  })
  lastNameGroups.value = [...variantsByKey.entries()]
    .map(([key, variants]) => ({
      key,
      label: [...variants].sort((a, b) => a.localeCompare(b, 'ru')).join(' / '),
    }))
    .sort((a, b) => a.label.localeCompare(b.label, 'ru'))

  edges.value = laidOut.edges.map((e) => {
    const style = edgeStyle[e.kind]
    return {
      id: e.id,
      source: e.source,
      target: e.target,
      // parent-union is a plain diagonal from each parent's side straight
      // into the union dot — no right-angle bends. union-child still uses
      // smoothstep since it's the one that has to fan out to several
      // children with clean corners.
      type: e.kind === 'union-child' || e.kind === 'sibling' ? 'smoothstep' : 'straight',
      sourceHandle: e.sourceHandle,
      targetHandle: e.targetHandle,
      zIndex: e.kind === 'spouse' ? 1 : 0,
      markerEnd: style.arrow ? MarkerType.ArrowClosed : undefined,
      style: { stroke: style.stroke, strokeDasharray: style.dash, strokeWidth: 2 },
    }
  }) as unknown as Edge[]

}

onMounted(loadTree)

function onNodeClick(event: { node: Node }) {
  if (event.node.type !== 'person') return
  openPersonId.value = event.node.id
}

async function initializeView() {
  if (initializedView) return
  initializedView = true
  await fitView({ padding: 0.1, maxZoom: 1 })
  if (!window.matchMedia('(max-width: 760px)').matches || getViewport().zoom >= 0.75) return
  // At overview scale a large tree has no legible names on a phone.
  const first = getNodes.value.filter(node => node.type === 'person')
    .sort((a, b) => a.position.y - b.position.y || a.position.x - b.position.x)[0]
  if (first) focusPerson(first.id)
}

function focusPerson(id: string) {
  finderOpen.value = false
  void fitView({ nodes: [id], minZoom: 1, maxZoom: 1 })
}

function dismissMenu() {
  if (!menuOpen.value) return
  menuOpen.value = false
  menuButton.value?.focus()
}

function openCreate() {
  creatingNew.value = true
}

async function onModalClosed(shouldRefresh: boolean) {
  openPersonId.value = null
  creatingNew.value = false
  if (shouldRefresh) await loadTree()
}

async function closePhotoLibrary() {
  photoLibraryOpen.value = false
  if (photosChanged.value) {
    photosChanged.value = false
    await loadTree()
  }
}
</script>

<template>
  <div class="tree-page">
    <header class="toolbar" @keydown.esc="dismissMenu">
      <h1>{{ selectedTree?.name ?? 'Семейное дерево' }}</h1>
      <button v-if="people.length" type="button" class="btn btn-ghost find-button" @click="menuOpen = false; finderOpen = true">Найти</button>
      <button ref="menuButton" type="button" class="btn btn-ghost menu-toggle" aria-controls="tree-actions"
        :aria-expanded="menuOpen" @click="menuOpen = !menuOpen">Меню</button>
      <div id="tree-actions" class="toolbar-actions" :class="{ 'is-open': menuOpen }">
        <select v-model="highlightedKey" class="last-name-select" aria-label="Подсветить фамилию" @change="menuOpen = false">
          <option value="">Подсветить фамилию…</option>
          <option v-for="group in lastNameGroups" :key="group.key" :value="group.key">{{ group.label }}</option>
        </select>
        <button v-if="nodes.length" class="btn" @click="menuOpen = false; openCreate()">+ Новый человек</button>
        <button type="button" class="btn btn-ghost" @click="menuOpen = false; photoLibraryOpen = true">Фототека</button>
        <button class="btn btn-ghost" @click="clearSelectedTree">Сменить дерево</button>
        <span v-if="session" class="user-name">{{ session.displayName }}</span>
        <button class="btn btn-ghost" @click="clearSession">Выйти</button>
      </div>
    </header>

    <div class="canvas" @pointerdown.capture="menuOpen = false">
      <div v-if="loading && !nodes.length" class="loading">Загрузка дерева…</div>
      <div v-else-if="loadError" class="loading" role="alert">
        <p>{{ loadError }}</p>
        <button class="btn btn-ghost" @click="loadTree">Повторить</button>
      </div>
      <div v-else-if="!nodes.length" class="loading empty-tree">
        <span>В этом дереве пока нет людей.</span>
        <button type="button" class="btn" @click="openCreate">Добавить первого человека</button>
      </div>
      <VueFlow
        v-else
        v-model:nodes="nodes"
        v-model:edges="edges"
        :nodes-connectable="false"
        :edges-updatable="false"
        @nodes-initialized="initializeView"
        :node-drag-threshold="5"
        :min-zoom="0.035"
        :max-zoom="2.5"
        @node-click="onNodeClick"
      >
        <template #node-person="props">
          <PersonNode
            :data="props.data"
            :selected="props.selected"
            :highlighted="!!highlightedKey && surnameKey(props.data.lastName) === highlightedKey"
            :dimmed="!!highlightedKey && surnameKey(props.data.lastName) !== highlightedKey"
          />
        </template>
        <template #node-union>
          <UnionNode />
        </template>
        <Background :gap="24" />
        <Controls />
      </VueFlow>
    </div>

    <PersonFinder v-if="finderOpen" :people="people" @choose="focusPerson" @close="finderOpen = false" />
    <PersonEditModal
      v-if="openPersonId || creatingNew"
      :person-id="openPersonId"
      @close="onModalClosed"
    />
    <TreePhotoLibrary v-if="photoLibraryOpen" @changed="photosChanged = true" @close="closePhotoLibrary" />
  </div>
</template>

<style scoped>
.tree-page {
  display: flex;
  flex-direction: column;
  height: 100vh;
  height: 100dvh;
}
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding: 12px 20px;
  border-bottom: 1px solid #e3e6ea;
  background: #fff;
  z-index: 5;
}
.toolbar h1 {
  font-size: 18px;
  margin: 0;
}
.toolbar-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.last-name-select {
  padding: 6px 8px;
  border: 1px solid #d6dbe3;
  border-radius: 7px;
  font-size: 13px;
  color: #1c1e21;
  background: #fff;
}
.user-name {
  font-size: 13px;
  color: #6b7280;
  margin-left: 4px;
}
.canvas {
  flex: 1;
  min-height: 0;
  position: relative;
  background: #f7f8fa;
}
.loading {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: #6b7280;
}
.empty-tree {
  flex-direction: column;
}
.find-button { margin-left: auto; }
.menu-toggle { display: none; }
@media (max-width: 760px) {
  .toolbar { position: relative; flex-wrap: nowrap; padding: 6px 12px; }
  .toolbar h1 { flex: 1; min-width: 0; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; font-size: 16px; }
  .toolbar button, .toolbar select { min-height: 44px; }
  .menu-toggle { display: block; }
  .toolbar-actions { display: none; }
  .toolbar-actions.is-open {
    display: grid; position: absolute; top: 100%; right: 8px; width: min(280px, calc(100vw - 16px));
    max-height: calc(100dvh - 60px); overflow-y: auto; padding: 12px; border: 1px solid #d6dbe3;
    border-radius: 0 0 12px 12px; background: white; box-shadow: 0 8px 24px #17263826;
  }
  .last-name-select { min-width: 0; max-width: 100%; font-size: 16px; }
  .canvas :deep(.vue-flow__controls-button) { width: 44px; height: 44px; }
}
</style>
