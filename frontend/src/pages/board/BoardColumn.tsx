import { useDroppable } from '@dnd-kit/react'
import type { Issue, IssueStatus } from '../../api/types'
import { StatusBadge } from '../../components/IssueBadges'
import { statusLabel } from '../../lib/issueMeta'
import { BoardCard } from './BoardCard'

interface BoardColumnProps {
  status: IssueStatus
  issues: Issue[]
  workspaceId: string
  projectId: string
  canMove: boolean
  onMove: (issue: Issue, status: IssueStatus) => void
}

export function BoardColumn({ status, issues, workspaceId, projectId, canMove, onMove }: BoardColumnProps) {
  // The column's droppable id is its status, so a drop target tells us the new status directly.
  const { ref, isDropTarget } = useDroppable({ id: status })

  return (
    <section
      ref={ref}
      aria-label={`${statusLabel[status]} column`}
      className={`flex min-h-48 w-72 shrink-0 flex-col rounded-lg border p-3 ${
        isDropTarget ? 'border-indigo-400 bg-indigo-50' : 'border-slate-200 bg-slate-100'
      }`}
    >
      <header className="mb-3 flex items-center justify-between">
        <StatusBadge status={status} />
        <span className="text-xs font-medium text-slate-500">{issues.length}</span>
      </header>

      {issues.length === 0 ? (
        <p className="rounded-md border border-dashed border-slate-300 py-6 text-center text-xs text-slate-500">
          No issues
        </p>
      ) : (
        <ul className="space-y-3">
          {issues.map((issue) => (
            <BoardCard
              key={issue.id}
              issue={issue}
              href={`/w/${workspaceId}/projects/${projectId}/issues/${issue.number}`}
              canMove={canMove}
              onMove={onMove}
            />
          ))}
        </ul>
      )}
    </section>
  )
}