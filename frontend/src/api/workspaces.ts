import { api } from './client'
import type { Member, Workspace, WorkspaceRole } from './types'

const base = (workspaceId: string) => `/api/workspaces/${workspaceId}`

export function listWorkspaces() {
  return api<Workspace[]>('/api/workspaces')
}

export function createWorkspace(name: string) {
  return api<Workspace>('/api/workspaces', { method: 'POST', body: { name } })
}

export function getWorkspace(workspaceId: string) {
  return api<Workspace>(base(workspaceId))
}

export function renameWorkspace(workspaceId: string, name: string) {
  return api<Workspace>(base(workspaceId), { method: 'PATCH', body: { name } })
}

export function deleteWorkspace(workspaceId: string) {
  return api<void>(base(workspaceId), { method: 'DELETE' })
}

export function listMembers(workspaceId: string) {
  return api<Member[]>(`${base(workspaceId)}/members`)
}

export function changeMemberRole(workspaceId: string, userId: string, role: WorkspaceRole) {
  return api<Member>(`${base(workspaceId)}/members/${userId}`, { method: 'PATCH', body: { role } })
}

export function removeMember(workspaceId: string, userId: string) {
  return api<void>(`${base(workspaceId)}/members/${userId}`, { method: 'DELETE' })
}

export function leaveWorkspace(workspaceId: string) {
  return api<void>(`${base(workspaceId)}/leave`, { method: 'POST' })
}

export function transferOwnership(workspaceId: string, newOwnerId: string) {
  return api<void>(`${base(workspaceId)}/transfer-ownership`, {
    method: 'POST',
    body: { newOwnerId },
  })
}