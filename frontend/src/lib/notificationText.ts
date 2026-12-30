import type { AppNotification } from '../api/types'
import { issueStatuses, statusLabel } from './issueMeta'

/** The sentence shown for a notification. The server stores facts; wording lives here. */
export function describeNotification(notification: AppNotification): string {
  const who = notification.actor?.fullName ?? 'Someone'
  const issue = `${notification.issueKey}: ${notification.issueTitle}`

  switch (notification.type) {
    case 'ISSUE_ASSIGNED':
      return `${who} assigned you ${issue}`
    case 'COMMENT_ADDED':
      return `${who} commented on ${issue}`
    case 'STATUS_CHANGED': {
      const status = issueStatuses.find((candidate) => candidate === notification.detail)
      const target = status ? statusLabel[status] : 'a new status'
      return `${who} moved ${notification.issueKey} to ${target}: ${notification.issueTitle}`
    }
  }
}