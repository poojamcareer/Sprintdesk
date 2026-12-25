import { useDraggable } from '@dnd-kit/react'
import { Link } from 'react-router'
import type { Issue, IssueStatus } from '../../api/types'
import { Avatar } from '../../components/Avatar'
import { LabelChip, PriorityBadge, TypeBadge } from '../../components/IssueBadges'
import { formatLocalDate, isOverdue } from '../../lib/format'
import { issueStatuses, statusLabel } from '../../lib/issueMeta'

interface IssueCardBodyProps {
  issue: Issue
  /** When given, the title is a link. The floating copy shown while dragging has none. */
  href?: string
}

/** Pure display, shared by the real card and the floating copy shown while dragging. */
export function IssueCardBody({ issue, href }: IssueCardBodyProps) {
  const overdue = isOverdue(issue.dueDate, issue.status)

  return (
    <>
      <div className="flex flex-wrap items-center gap-2">
        <span className="font-mono text-xs font-semibold text-slate-500">{issue.key}</span>
        <TypeBadge type={issue.type} />
        <PriorityBadge priority={issue.priority} />
      </div>
      <p className="mt-2 break-words text-sm font-medium text-slate-900">
        {href ? (
          <Link to={href} className="hover:text-indigo-600 hover:underline">
            {issue.title}
          </Link>
        ) : (
          issue.title
        )}
      </p>
      {issue.labels.length > 0 && (
        <div className="mt-2 flex flex-wrap gap-1.5">
          {issue.labels.map((label) => (
            <LabelChip key={label.id} label={label} />
          ))}
        </div>
      )}
      <div className="mt-3 flex items-center justify-between gap-2 text-xs text-slate-500">
        <span className={overdue ? 'font-medium text-red-600' : ''}>
          {issue.dueDate ? `Due ${formatLocalDate(issue.dueDate)}` : ''}
        </span>
        {issue.assignee ? (
          <Avatar name={issue.assignee.fullName} />
        ) : (
          <span>Unassigned</span>
        )}
      </div>
    </>
  )
}

interface BoardCardProps {
  issue: Issue
  href: string
  canMove: boolean
  onMove: (issue: Issue, status: IssueStatus) => void
}

export function BoardCard({ issue, href, canMove, onMove }: BoardCardProps) {
  const { ref, handleRef, isDragging } = useDraggable({ id: issue.id, disabled: !canMove })

  return (
    <li
      ref={ref}
      className={`rounded-lg border border-slate-200 bg-white p-3 shadow-sm ${isDragging ? 'opacity-40' : ''}`}
    >
      <div className="flex items-start gap-2">
        {canMove && (
          <button
            type="button"
            ref={handleRef}
            aria-label={`Drag ${issue.key}`}
            className="mt-0.5 cursor-grab touch-none rounded px-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600 active:cursor-grabbing"
          >
            ⠿
          </button>
        )}
        <div className="min-w-0 flex-1">
          <IssueCardBody issue={issue} href={href} />
        </div>
      </div>

      {canMove && (
        <select
          aria-label={`Move ${issue.key} to another column`}
          value={issue.status}
          onChange={(event) => {
            // Read the value now: a controlled <select> snaps back as soon as this handler returns.
            const status = event.target.value as IssueStatus
            onMove(issue, status)
          }}
          className="mt-3 w-full rounded-md border border-slate-300 bg-white px-2 py-1 text-xs text-slate-700"
        >
          {issueStatuses.map((status) => (
            <option key={status} value={status}>
              Move to: {statusLabel[status]}
            </option>
          ))}
        </select>
      )}
    </li>
  )
}