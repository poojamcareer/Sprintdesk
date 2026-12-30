import type { QueryKey } from '@tanstack/react-query'

export const eventTypes = [
  'WORKSPACE_CHANGED',
  'PROJECT_CHANGED',
  'ISSUE_CREATED',
  'ISSUE_UPDATED',
  'ISSUE_STATUS_CHANGED',
  'ISSUE_ASSIGNED',
  'ISSUE_LABELS_CHANGED',
  'ISSUE_DELETED',
  'COMMENT_ADDED',
  'COMMENT_UPDATED',
  'COMMENT_DELETED',
  'MEMBERS_CHANGED',
  'LABELS_CHANGED',
  'NOTIFICATION_CREATED',
] as const

export type RealtimeEventType = (typeof eventTypes)[number]

export interface RealtimeEvent {
  type: RealtimeEventType
  workspaceId: string
  projectId: string | null
  issueNumber: number | null
  occurredAt: string
}

function isEventType(value: unknown): value is RealtimeEventType {
  return typeof value === 'string' && (eventTypes as readonly string[]).includes(value)
}

/** Reads a message body. Anything unexpected (bad JSON, an unknown type) is ignored. */
export function parseRealtimeEvent(body: string): RealtimeEvent | null {
  let data: unknown
  try {
    data = JSON.parse(body)
  } catch {
    return null
  }
  if (typeof data !== 'object' || data === null) {
    return null
  }

  const record = data as Record<string, unknown>
  const type = record.type
  const workspaceId = record.workspaceId
  const projectId = record.projectId
  const issueNumber = record.issueNumber
  const occurredAt = record.occurredAt

  if (!isEventType(type) || typeof workspaceId !== 'string') {
    return null
  }
  return {
    type,
    workspaceId,
    projectId: typeof projectId === 'string' ? projectId : null,
    issueNumber: typeof issueNumber === 'number' ? issueNumber : null,
    occurredAt: typeof occurredAt === 'string' ? occurredAt : '',
  }
}

/** Which cached queries are now stale? The keys match the ones the pages use, as prefixes. */
export function queryKeysFor(event: RealtimeEvent): QueryKey[] {
  const workspace = event.workspaceId
  const project = event.projectId
  const number = event.issueNumber === null ? null : String(event.issueNumber)

  switch (event.type) {
    case 'ISSUE_CREATED':
    case 'ISSUE_UPDATED':
    case 'ISSUE_STATUS_CHANGED':
    case 'ISSUE_ASSIGNED':
    case 'ISSUE_LABELS_CHANGED':
    case 'ISSUE_DELETED': {
      // ['issues', workspace, project] also covers every list and board query below it
      const keys: QueryKey[] = [project ? ['issues', workspace, project] : ['issues', workspace]]
      if (project && number) {
        keys.push(['issue', workspace, project, number])
      }
      if (event.type === 'ISSUE_DELETED') {
        keys.push(['notifications']) // the issue's notifications are deleted with it
      }
      return keys
    }
    case 'COMMENT_ADDED':
    case 'COMMENT_UPDATED':
    case 'COMMENT_DELETED':
      return [project && number ? ['comments', workspace, project, number] : ['comments', workspace]]
    case 'PROJECT_CHANGED':
      return [['projects', workspace], ['project', workspace]]
    case 'MEMBERS_CHANGED':
      // Losing or gaining a workspace changes which notifications you may see.
      return [
        ['members', workspace],
        ['invitations', workspace],
        ['workspace', workspace],
        ['workspaces'],
        ['notifications'],
      ]
    case 'LABELS_CHANGED':
      return [['labels', workspace], ['issues', workspace], ['issue', workspace]]
    case 'WORKSPACE_CHANGED':
      return [['workspace', workspace], ['workspaces'], ['notifications']]
    case 'NOTIFICATION_CREATED':
      return [['notifications']]
  }
}