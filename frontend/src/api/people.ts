import type { Person, PersonInput, Relatives } from '../types/domain'
import { treeRequest } from './http'

export function listPersons(search = '', signal?: AbortSignal): Promise<Person[]> {
  const query = new URLSearchParams({ search })
  return treeRequest<Person[]>(`/persons?${query}`, { signal })
}

export function getPerson(id: string): Promise<Person> {
  return treeRequest<Person>(`/persons/${id}`)
}

export function createPerson(input: PersonInput): Promise<Person> {
  return treeRequest<Person>('/persons', { method: 'POST', body: input })
}

export function updatePerson(id: string, input: PersonInput): Promise<Person> {
  return treeRequest<Person>(`/persons/${id}`, { method: 'PUT', body: input })
}

export function deletePerson(id: string): Promise<void> {
  return treeRequest<void>(`/persons/${id}`, { method: 'DELETE' })
}

export function getRelatives(id: string): Promise<Relatives> {
  return treeRequest<Relatives>(`/persons/${id}/relatives`)
}
