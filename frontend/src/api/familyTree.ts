import { apiRequest } from './http'

export interface FamilyTreeSummary {
  id: number
  name: string
}

export function findTreesByUser(userId: number): Promise<FamilyTreeSummary[]> {
  return apiRequest<FamilyTreeSummary[]>(`/family-tree/find-by-user/${userId}`)
}

export function createTree(name: string): Promise<FamilyTreeSummary> {
  return apiRequest<FamilyTreeSummary>('/family-tree', { method: 'POST', body: { name } })
}
