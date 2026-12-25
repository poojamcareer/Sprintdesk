import type { IssuePriority, IssueStatus, IssueType } from '../api/types'

export const issueStatuses: IssueStatus[] = ['BACKLOG', 'TODO', 'IN_PROGRESS', 'IN_REVIEW', 'DONE']
export const issuePriorities: IssuePriority[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL']
export const issueTypes: IssueType[] = ['TASK', 'BUG', 'STORY', 'FEATURE']

export const statusLabel: Record<IssueStatus, string> = {
  BACKLOG: 'Backlog',
  TODO: 'To do',
  IN_PROGRESS: 'In progress',
  IN_REVIEW: 'In review',
  DONE: 'Done',
}

export const statusClass: Record<IssueStatus, string> = {
  BACKLOG: 'bg-slate-100 text-slate-700',
  TODO: 'bg-sky-100 text-sky-700',
  IN_PROGRESS: 'bg-amber-100 text-amber-800',
  IN_REVIEW: 'bg-violet-100 text-violet-700',
  DONE: 'bg-emerald-100 text-emerald-700',
}

export const priorityLabel: Record<IssuePriority, string> = {
  LOW: 'Low',
  MEDIUM: 'Medium',
  HIGH: 'High',
  CRITICAL: 'Critical',
}

export const priorityClass: Record<IssuePriority, string> = {
  LOW: 'bg-slate-100 text-slate-600',
  MEDIUM: 'bg-sky-100 text-sky-700',
  HIGH: 'bg-orange-100 text-orange-700',
  CRITICAL: 'bg-red-100 text-red-700',
}

export const typeLabel: Record<IssueType, string> = {
  TASK: 'Task',
  BUG: 'Bug',
  STORY: 'Story',
  FEATURE: 'Feature',
}

export const typeClass: Record<IssueType, string> = {
  TASK: 'bg-slate-100 text-slate-700',
  BUG: 'bg-red-100 text-red-700',
  STORY: 'bg-emerald-100 text-emerald-700',
  FEATURE: 'bg-indigo-100 text-indigo-700',
}