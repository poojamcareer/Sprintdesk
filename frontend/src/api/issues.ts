import { api } from './client'
import type { Issue, IssuePriority, IssueStatus, IssueType, Page } from './types'

export interface IssueQuery {
  status?: IssueStatus
  priority?: IssuePriority
  type?: IssueType
  assigneeId?: string
  unassigned?: boolean
  labelId?: string
  q?: string
  page: number
  size: number
  sort: string
  direction: 'asc' | 'desc'
}

export interface NewIssue {
  title: string
  description?: string
  type: IssueType
  priority: IssuePriority
  status: IssueStatus
  assigneeId?: string
  dueDate?: string
}

export interface IssueChanges {
  title: string
  description: string | null
  type: IssueType
  priority: IssuePriority
  dueDate: string | null
}

type IssueRef = number | string

const issuesPath = (workspaceId: string, projectId: string) =>
  `/api/workspaces/${workspaceId}/projects/${projectId}/issues`

export function listIssues(workspaceId: string, projectId: string, query: IssueQuery) {
  return api<Page<Issue>>(issuesPath(workspaceId, projectId), {
    params: {
      status: query.status,
      priority: query.priority,
      type: query.type,
      assigneeId: query.assigneeId,
      unassigned: query.unassigned ? true : undefined,
      labelId: query.labelId,
      q: query.q,
      page: query.page,
      size: query.size,
      sort: query.sort,
      direction: query.direction,
    },
  })
}

export function getIssue(workspaceId: string, projectId: string, number: IssueRef) {
  return api<Issue>(`${issuesPath(workspaceId, projectId)}/${number}`)
}

export function createIssue(workspaceId: string, projectId: string, issue: NewIssue) {
  return api<Issue>(issuesPath(workspaceId, projectId), { method: 'POST', body: issue })
}

export function updateIssue(workspaceId: string, projectId: string, number: IssueRef, changes: IssueChanges) {
  return api<Issue>(`${issuesPath(workspaceId, projectId)}/${number}`, { method: 'PUT', body: changes })
}

export function changeIssueStatus(workspaceId: string, projectId: string, number: IssueRef, status: IssueStatus) {
  return api<Issue>(`${issuesPath(workspaceId, projectId)}/${number}/status`, {
    method: 'PATCH',
    body: { status },
  })
}

export function assignIssue(workspaceId: string, projectId: string, number: IssueRef, assigneeId: string | null) {
  return api<Issue>(`${issuesPath(workspaceId, projectId)}/${number}/assignee`, {
    method: 'PUT',
    body: { assigneeId },
  })
}

export function setIssueLabels(workspaceId: string, projectId: string, number: IssueRef, labelIds: string[]) {
  return api<Issue>(`${issuesPath(workspaceId, projectId)}/${number}/labels`, {
    method: 'PUT',
    body: { labelIds },
  })
}

export function deleteIssue(workspaceId: string, projectId: string, number: IssueRef) {
  return api<void>(`${issuesPath(workspaceId, projectId)}/${number}`, { method: 'DELETE' })
}