import { api } from './client'
import type { AuthResponse, User } from './types'

export function login(email: string, password: string) {
  return api<AuthResponse>('/api/auth/login', {
    method: 'POST',
    body: { email, password },
    auth: false,
  })
}

export function register(fullName: string, email: string, password: string) {
  return api<User>('/api/auth/register', {
    method: 'POST',
    body: { fullName, email, password },
    auth: false,
  })
}

export function logout() {
  return api<void>('/api/auth/logout', { method: 'POST', auth: false })
}