import { api } from './client'
import type { Invitation, InvitationCreated, Workspace, WorkspaceRole } from './types'

const base = (workspaceId: string) => `/api/workspaces/${workspaceId}/invitations`

export function listInvitations(workspaceId: string) {
  return api<Invitation[]>(base(workspaceId))
}

export function createInvitation(workspaceId: string, email: string, role: WorkspaceRole) {
  return api<InvitationCreated>(base(workspaceId), { method: 'POST', body: { email, role } })
}

export function revokeInvitation(workspaceId: string, invitationId: string) {
  return api<void>(`${base(workspaceId)}/${invitationId}`, { method: 'DELETE' })
}

export function acceptInvitation(token: string) {
  return api<Workspace>('/api/invitations/accept', { method: 'POST', body: { token } })
}