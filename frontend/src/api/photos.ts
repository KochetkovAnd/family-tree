import type { Photo } from '../types/domain'
import { treeBlob, treeRequest } from './http'

export type PhotoVariant = 'content' | 'thumbnail'

export function getPhotos(personId: string, signal?: AbortSignal): Promise<Photo[]> {
  return treeRequest<Photo[]>(`/persons/${personId}/photos`, { signal })
}

export function uploadPhoto(personId: string, file: File, preview: Blob): Promise<Photo> {
  const body = new FormData()
  body.set('file', file)
  body.set('preview', preview, 'preview.png')
  return treeRequest<Photo>(`/persons/${personId}/photos`, { method: 'POST', body })
}

export function setPrimaryPhoto(personId: string, photoId: string): Promise<void> {
  return treeRequest<void>(`/persons/${personId}/primary-photo`, { method: 'PUT', body: { photoId } })
}

export function removePhotoTag(personId: string, photoId: string): Promise<void> {
  return treeRequest<void>(`/persons/${personId}/photos/${photoId}`, { method: 'DELETE' })
}

export function getPhotoFile(photoId: string, variant: PhotoVariant, signal?: AbortSignal): Promise<Blob> {
  return treeBlob(`/photos/${photoId}/${variant}`, signal)
}
