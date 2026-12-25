import { api } from './client'
import type { Project } from './types'

export interface NewProject {
  key: string
  name: string
  description?: string
}

const base = (workspaceId: string) => `/api/workspaces/${workspaceId}/projects`

export function listProjects(workspaceId: string, archived: boolean) {
  return api<Project[]>(base(workspaceId), { params: { archived } })
}

export function getProject(workspaceId: string, projectId: string) {
  return api<Project>(`${base(workspaceId)}/${projectId}`)
}

export function createProject(workspaceId: string, project: NewProject) {
  return api<Project>(base(workspaceId), { method: 'POST', body: project })
}

export function archiveProject(workspaceId: string, projectId: string) {
  return api<Project>(`${base(workspaceId)}/${projectId}/archive`, { method: 'POST' })
}

export function unarchiveProject(workspaceId: string, projectId: string) {
  return api<Project>(`${base(workspaceId)}/${projectId}/unarchive`, { method: 'POST' })
}

export function deleteProject(workspaceId: string, projectId: string) {
  return api<void>(`${base(workspaceId)}/${projectId}`, { method: 'DELETE' })
}