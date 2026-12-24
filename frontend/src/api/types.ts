export type WorkspaceRole = 'OWNER' | 'ADMIN' | 'MEMBER' | 'VIEWER'

export interface User {
  id: string
  email: string
  fullName: string
  emailVerified: boolean
  createdAt: string
}

export interface AuthResponse {
  accessToken: string
  tokenType: string
  expiresIn: number
  user: User
}

export interface Workspace {
  id: string
  name: string
  slug: string
  myRole: WorkspaceRole
  createdAt: string
}

export interface Member {
  userId: string
  email: string
  fullName: string
  role: WorkspaceRole
  joinedAt: string
}

export interface Project {
  id: string
  workspaceId: string
  key: string
  name: string
  description?: string | null
  archived: boolean
  createdAt: string
  updatedAt: string
}

export type InvitationStatus = 'PENDING' | 'ACCEPTED' | 'REVOKED' | 'EXPIRED'

export interface Invitation {
  id: string
  email: string
  role: WorkspaceRole
  status: InvitationStatus
  expiresAt: string
  createdAt: string
}

export interface InvitationCreated {
  invitation: Invitation
  inviteToken: string
}