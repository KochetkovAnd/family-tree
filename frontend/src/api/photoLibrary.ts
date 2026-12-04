import type { Photo } from '../types/domain'
import { treeRequest } from './http'

export interface TreePhoto {
  id: string
  contentType: string
  personIds: string[]
}

export function getTreePhotos(signal?: AbortSignal): Promise<TreePhoto[]> {
  return treeRequest<TreePhoto[]>('/photos', { signal })
}

export function uploadTreePhoto(file: File, preview: Blob): Promise<TreePhoto> {
  const body = new FormData()
  body.set('file', file)
  body.set('preview', preview, 'preview.png')
  return treeRequest<TreePhoto>('/photos', { method: 'POST', body })
}

export function tagPhoto(personId: string, photoId: string): Promise<Photo> {
  return treeRequest<Photo>(`/persons/${personId}/photos/${photoId}`, { method: 'PUT' })
}

export function deleteTreePhoto(photoId: string): Promise<void> {
  return treeRequest<void>(`/photos/${photoId}`, { method: 'DELETE' })
}
