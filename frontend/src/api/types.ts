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

export type IssueStatus = 'BACKLOG' | 'TODO' | 'IN_PROGRESS' | 'IN_REVIEW' | 'DONE'
export type IssuePriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'
export type IssueType = 'TASK' | 'BUG' | 'STORY' | 'FEATURE'

export interface UserSummary {
  id: string
  fullName: string
  email: string
}

export interface Label {
  id: string
  name: string
  color: string
}

export interface Issue {
  id: string
  key: string
  number: number
  projectId: string
  title: string
  description?: string | null
  type: IssueType
  priority: IssuePriority
  status: IssueStatus
  assignee?: UserSummary | null
  reporter: UserSummary
  labels: Label[]
  dueDate?: string | null
  createdAt: string
  updatedAt: string
}

export interface IssueComment {
  id: string
  body: string
  author: UserSummary
  edited: boolean
  createdAt: string
  updatedAt: string
}

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
} 
export type NotificationType = 'ISSUE_ASSIGNED' | 'STATUS_CHANGED' | 'COMMENT_ADDED'

export interface AppNotification {
  id: string
  type: NotificationType
  detail?: string | null
  workspaceId: string
  workspaceName: string
  projectId: string
  issueNumber: number
  issueKey: string
  issueTitle: string
  actor?: UserSummary | null
  read: boolean
  createdAt: string
}