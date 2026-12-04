import type { Relationship } from '../types/domain'
import { treeRequest } from './http'

export function listRelationships(personId: string): Promise<Relationship[]> {
  const query = new URLSearchParams({ personId })
  return treeRequest<Relationship[]>(`/relationships?${query}`)
}

export function createRelationship(input: Omit<Relationship, 'id'>): Promise<Relationship> {
  return treeRequest<Relationship>('/relationships', { method: 'POST', body: input })
}

export function deleteRelationship(id: string): Promise<void> {
  return treeRequest<void>(`/relationships/${id}`, { method: 'DELETE' })
}
