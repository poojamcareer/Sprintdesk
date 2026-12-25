import type { IssueQuery } from '../../api/issues'
import { issuePriorities, issueStatuses, issueTypes } from '../../lib/issueMeta'

export const PAGE_SIZE = 20

export const sortOptions = [
  { value: 'number,desc', label: 'Newest first', sort: 'number', direction: 'desc' },
  { value: 'number,asc', label: 'Oldest first', sort: 'number', direction: 'asc' },
  { value: 'updatedAt,desc', label: 'Recently updated', sort: 'updatedAt', direction: 'desc' },
  { value: 'dueDate,asc', label: 'Due date (soonest)', sort: 'dueDate', direction: 'asc' },
] as const

function pick<T extends string>(value: string | null, allowed: readonly T[]): T | undefined {
  return allowed.find((candidate) => candidate === value)
}

/** Turns the address-bar parameters into an API query. Unknown values are ignored. */
export function parseIssueQuery(params: URLSearchParams): IssueQuery {
  const sortParam = params.get('sort')
  const chosen = sortOptions.find((option) => option.value === sortParam) ?? sortOptions[0]
  const assignee = params.get('assignee')
  const page = Number.parseInt(params.get('page') ?? '0', 10)

  return {
    status: pick(params.get('status'), issueStatuses),
    priority: pick(params.get('priority'), issuePriorities),
    type: pick(params.get('type'), issueTypes),
    assigneeId: assignee && assignee !== 'unassigned' ? assignee : undefined,
    unassigned: assignee === 'unassigned',
    labelId: params.get('label') || undefined,
    q: params.get('q')?.trim() || undefined,
    page: Number.isFinite(page) && page > 0 ? page : 0,
    size: PAGE_SIZE,
    sort: chosen.sort,
    direction: chosen.direction,
  }
}