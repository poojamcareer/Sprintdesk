import { api } from './client'
import type { Label } from './types'

const labelsPath = (workspaceId: string) => `/api/workspaces/${workspaceId}/labels`

export function listLabels(workspaceId: string) {
  return api<Label[]>(labelsPath(workspaceId))
}

export function createLabel(workspaceId: string, name: string, color: string) {
  return api<Label>(labelsPath(workspaceId), { method: 'POST', body: { name, color } })
}

export function updateLabel(workspaceId: string, labelId: string, name: string, color: string) {
  return api<Label>(`${labelsPath(workspaceId)}/${labelId}`, { method: 'PUT', body: { name, color } })
}

export function deleteLabel(workspaceId: string, labelId: string) {
  return api<void>(`${labelsPath(workspaceId)}/${labelId}`, { method: 'DELETE' })
}