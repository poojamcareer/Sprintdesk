import { QueryClient } from '@tanstack/react-query'
import { describe, expect, it } from 'vitest'
import { parseRealtimeEvent, queryKeysFor } from './events'
import type { RealtimeEvent } from './events'

const base = { workspaceId: 'w1', projectId: 'p1', issueNumber: 7, occurredAt: '2026-12-25T10:00:00Z' }

function event(type: RealtimeEvent['type'], overrides: Partial<RealtimeEvent> = {}): RealtimeEvent {
  return { type, ...base, ...overrides }
}

describe('parseRealtimeEvent', () => {
  it('reads a well-formed event', () => {
    const body = JSON.stringify({ type: 'ISSUE_STATUS_CHANGED', ...base })
    expect(parseRealtimeEvent(body)).toEqual(event('ISSUE_STATUS_CHANGED'))
  })

  it('turns missing project and issue number into null', () => {
    const body = JSON.stringify({ type: 'MEMBERS_CHANGED', workspaceId: 'w1', projectId: null, issueNumber: null })
    expect(parseRealtimeEvent(body)).toMatchObject({ projectId: null, issueNumber: null })
  })

  it('ignores unknown types, broken JSON and incomplete events', () => {
    expect(parseRealtimeEvent(JSON.stringify({ type: 'SOMETHING_NEW', workspaceId: 'w1' }))).toBeNull()
    expect(parseRealtimeEvent('{not json')).toBeNull()
    expect(parseRealtimeEvent('"just a string"')).toBeNull()
    expect(parseRealtimeEvent(JSON.stringify({ type: 'ISSUE_CREATED' }))).toBeNull()
  })
})

describe('queryKeysFor', () => {
      it('refreshes the notification list and badge when a notification arrives', () => {
    const keys = queryKeysFor(event('NOTIFICATION_CREATED'))
    expect(keys).toEqual([['notifications']])

    const queryClient = new QueryClient()
    queryClient.setQueryData(['notifications', 'unread-count'], { count: 1 })
    queryClient.setQueryData(['notifications', 'list', false, 0], {})
    for (const queryKey of keys) {
      void queryClient.invalidateQueries({ queryKey })
    }
    expect(queryClient.getQueryState(['notifications', 'unread-count'])?.isInvalidated).toBe(true)
    expect(queryClient.getQueryState(['notifications', 'list', false, 0])?.isInvalidated).toBe(true)
  })
  it('refreshes the issue list and the issue itself for a status change', () => {
    expect(queryKeysFor(event('ISSUE_STATUS_CHANGED'))).toEqual([
      ['issues', 'w1', 'p1'],
      ['issue', 'w1', 'p1', '7'],
    ])
  })

  it('refreshes only the lists when a new issue has no number yet', () => {
    expect(queryKeysFor(event('ISSUE_CREATED', { issueNumber: null }))).toEqual([['issues', 'w1', 'p1']])
  })

  it('refreshes the comments of the right issue', () => {
    expect(queryKeysFor(event('COMMENT_ADDED'))).toEqual([['comments', 'w1', 'p1', '7']])
  })

  it('refreshes members, invitations and workspaces when membership changes', () => {
    const keys = queryKeysFor(event('MEMBERS_CHANGED', { projectId: null, issueNumber: null }))
    expect(keys).toContainEqual(['members', 'w1'])
    expect(keys).toContainEqual(['workspaces'])
  })

  it('marks exactly the queries the pages use as stale', () => {
    const queryClient = new QueryClient()
    const listKey = ['issues', 'w1', 'p1', { page: 0 }]
    const boardKey = ['issues', 'w1', 'p1', 'board', '', '', '']
    const detailKey = ['issue', 'w1', 'p1', '7']
    const otherProject = ['issues', 'w1', 'p2', 'board', '', '', '']
    const otherIssue = ['issue', 'w1', 'p1', '8']
    for (const key of [listKey, boardKey, detailKey, otherProject, otherIssue]) {
      queryClient.setQueryData(key, {})
    }

    for (const queryKey of queryKeysFor(event('ISSUE_STATUS_CHANGED'))) {
      void queryClient.invalidateQueries({ queryKey })
    }

    expect(queryClient.getQueryState(listKey)?.isInvalidated).toBe(true)
    expect(queryClient.getQueryState(boardKey)?.isInvalidated).toBe(true)
    expect(queryClient.getQueryState(detailKey)?.isInvalidated).toBe(true)
    expect(queryClient.getQueryState(otherProject)?.isInvalidated).toBe(false)
    expect(queryClient.getQueryState(otherIssue)?.isInvalidated).toBe(false)
  })
})