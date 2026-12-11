import assert from 'node:assert/strict'
import test from 'node:test'
import { layoutTree } from '../src/composables/useTreeLayout.ts'

// Four generations with large sibling groups and one remarriage.
function makeExtendedFamily() {
  const graph = { nodes: [], edges: [] }
  function person(gender) {
    const id = String(graph.nodes.length + 1)
    graph.nodes.push({ id, firstName: 'Имя ' + id, lastName: 'Тест', gender })
    return id
  }
  function link(type, personAId, personBId) {
    graph.edges.push({ id: 'edge-' + graph.edges.length, type, personAId, personBId })
  }
  function couple(member) {
    const partner = person('FEMALE')
    link('SPOUSE', member, partner)
    return [member, partner]
  }
  function child(parents) {
    const id = person('MALE')
    for (const parent of parents) link('PARENT_CHILD', parent, id)
    return id
  }
  const founders = couple(person('MALE'))
  const children = Array.from({ length: 4 }, () => couple(child(founders)))
  for (const parents of children) {
    for (let i = 0; i < 3; i++) {
      const grandchildren = couple(child(parents))
      child(grandchildren)
      child(grandchildren)
    }
  }
  child(couple(children[0][0]))
  return graph
}

test('four generations keep every card and family connector visible', () => {
  const graph = makeExtendedFamily()
  const { nodes, unions, edges } = layoutTree(graph)
  assert.equal(nodes.length, 60)
  assert.equal(new Set(nodes.map(n => n.position.y)).size, 4)
  const card = new Map(nodes.map(n => [n.id, n.position]))
  for (const node of graph.nodes) assert.ok(card.has(node.id))
  for (const rel of graph.edges.filter(e => e.type === 'PARENT_CHILD')) {
    const union = edges.find(e => e.kind === 'union-child' && e.target === rel.personBId)?.source
    assert.ok(edges.some(e => e.source === rel.personAId && e.target === union))
    assert.ok(card.get(rel.personAId).y < card.get(rel.personBId).y)
  }
  for (const { id, position: dot } of unions) {
    for (const { id: personId, position: person } of nodes) {
      // Photo, two lines of name and years fill up to 140 px at full zoom.
      const overlap = dot.x < person.x + 170 && dot.x + 10 > person.x
        && dot.y < person.y + 140 && dot.y + 10 > person.y
      assert.equal(overlap, false, id + ' is hidden behind person ' + personId)
    }
  }
})

test('a sibling with no recorded parents follows branches anchored to parents', () => {
  const graph = {
    nodes: ['sibling', 'child', 'parent'].map(id => ({
      id, firstName: id, lastName: 'Тест', gender: null,
    })),
    edges: [
      { id: 'pc', type: 'PARENT_CHILD', personAId: 'parent', personBId: 'child' },
      { id: 'siblings', type: 'SIBLING', personAId: 'child', personBId: 'sibling' },
    ],
  }
  const card = new Map(layoutTree(graph).nodes.map(n => [n.id, n.position]))
  assert.equal(card.get('child').y, card.get('sibling').y)
  assert.ok(card.get('child').x < card.get('sibling').x)
})
