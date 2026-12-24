import { api } from './client'
import type { Workspace } from './types'

export function listWorkspaces() {
  return api<Workspace[]>('/api/workspaces')
}

export function createWorkspace(name: string) {
  return api<Workspace>('/api/workspaces', { method: 'POST', body: { name } })
}