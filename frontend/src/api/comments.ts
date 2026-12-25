import { api } from './client'
import type { IssueComment, Page } from './types'

const commentsPath = (workspaceId: string, projectId: string, number: string) =>
  `/api/workspaces/${workspaceId}/projects/${projectId}/issues/${number}/comments`

export function listComments(workspaceId: string, projectId: string, number: string) {
  return api<Page<IssueComment>>(commentsPath(workspaceId, projectId, number), {
    params: { page: 0, size: 100 },
  })
}

export function addComment(workspaceId: string, projectId: string, number: string, body: string) {
  return api<IssueComment>(commentsPath(workspaceId, projectId, number), { method: 'POST', body: { body } })
}

export function editComment(
  workspaceId: string,
  projectId: string,
  number: string,
  commentId: string,
  body: string,
) {
  return api<IssueComment>(`${commentsPath(workspaceId, projectId, number)}/${commentId}`, {
    method: 'PUT',
    body: { body },
  })
}

export function deleteComment(workspaceId: string, projectId: string, number: string, commentId: string) {
  return api<void>(`${commentsPath(workspaceId, projectId, number)}/${commentId}`, { method: 'DELETE' })
}