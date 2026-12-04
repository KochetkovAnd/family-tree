import { authHeader, clearSession } from '../auth/authState'
import { selectedTree } from '../state/selectedTree'
import { ApiError } from './errors'

const API_URL = '/api'

interface ApiOptions {
  method?: string
  body?: unknown
  authenticated?: boolean
  signal?: AbortSignal
}

async function request(
  path: string,
  { method = 'GET', body, authenticated = true, signal }: ApiOptions = {},
): Promise<Response> {
  const headers = new Headers(authenticated ? authHeader() : {})
  const multipart = body instanceof FormData
  if (body !== undefined && !multipart) headers.set('Content-Type', 'application/json')

  let response: Response
  try {
    response = await fetch(`${API_URL}${path}`, {
      method,
      headers,
      signal,
      body: multipart ? body : JSON.stringify(body),
    })
  } catch (error) {
    if (signal?.aborted) throw error
    throw new ApiError('NETWORK_ERROR', 'Не удалось связаться с сервером')
  }

  const requestToken = headers.get('Authorization')
  if (response.status === 401 && requestToken && requestToken === authHeader().Authorization) clearSession()
  if (!response.ok) {
    const data = await response.json().catch(() => null)
    throw new ApiError(data?.error ?? 'REQUEST_FAILED', data?.message ?? 'Не удалось выполнить запрос')
  }
  return response
}

export async function apiRequest<T>(path: string, options?: ApiOptions): Promise<T> {
  const response = await request(path, options)
  if (response.status === 204) return undefined as T

  const data = await response.json().catch(() => null)
  if (data === null) throw new ApiError('REQUEST_FAILED', 'Не удалось прочитать ответ сервера')
  return data as T
}

function treePath(path: string): string {
  const tree = selectedTree.value
  if (!tree) throw new ApiError('TREE_REQUIRED', 'Выберите дерево')
  return `/family-tree/${tree.id}${path}`
}

export function treeRequest<T>(path: string, options?: ApiOptions): Promise<T> {
  return apiRequest<T>(treePath(path), options)
}

export async function treeBlob(path: string, signal?: AbortSignal): Promise<Blob> {
  const response = await request(treePath(path), { signal })
  return response.blob()
}
