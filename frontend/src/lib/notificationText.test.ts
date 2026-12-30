import { describe, expect, it } from 'vitest'
import type { AppNotification } from '../api/types'
import { describeNotification } from './notificationText'

const base: AppNotification = {
  id: 'n1',
  type: 'ISSUE_ASSIGNED',
  detail: null,
  workspaceId: 'w1',
  workspaceName: 'Acme',
  projectId: 'p1',
  issueNumber: 7,
  issueKey: 'WEB-7',
  issueTitle: 'Fix login',
  actor: { id: 'u1', fullName: 'Alice Admin', email: 'alice@example.com' },
  read: false,
  createdAt: '2026-12-30T10:00:00Z',
}

describe('describeNotification', () => {
  it('describes an assignment and a comment', () => {
    expect(describeNotification(base)).toBe('Alice Admin assigned you WEB-7: Fix login')
    expect(describeNotification({ ...base, type: 'COMMENT_ADDED' })).toBe(
      'Alice Admin commented on WEB-7: Fix login',
    )
  })

  it('names the new status', () => {
    expect(describeNotification({ ...base, type: 'STATUS_CHANGED', detail: 'IN_PROGRESS' })).toBe(
      'Alice Admin moved WEB-7 to In progress: Fix login',
    )
  })

  it('falls back politely when the actor or the status is unknown', () => {
    const text = describeNotification({ ...base, type: 'STATUS_CHANGED', detail: 'SOMETHING_ELSE', actor: null })
    expect(text).toBe('Someone moved WEB-7 to a new status: Fix login')
  })
})