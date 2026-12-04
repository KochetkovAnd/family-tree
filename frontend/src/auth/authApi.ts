import { apiRequest } from '../api/http'
import type { AuthSession, LoginPayload } from './types'

export function login(payload: LoginPayload): Promise<AuthSession> {
  return apiRequest<AuthSession>('/auth/login', { method: 'POST', body: payload, authenticated: false })
}
