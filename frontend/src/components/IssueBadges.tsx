import type { IssuePriority, IssueStatus, IssueType, Label } from '../api/types'
import { readableTextColor } from '../lib/color'
import {
  priorityClass,
  priorityLabel,
  statusClass,
  statusLabel,
  typeClass,
  typeLabel,
} from '../lib/issueMeta'

const pill = 'inline-flex items-center rounded-full px-2 py-0.5 text-xs font-medium'

export function StatusBadge({ status }: { status: IssueStatus }) {
  return <span className={`${pill} ${statusClass[status]}`}>{statusLabel[status]}</span>
}

export function PriorityBadge({ priority }: { priority: IssuePriority }) {
  return <span className={`${pill} ${priorityClass[priority]}`}>{priorityLabel[priority]}</span>
}

export function TypeBadge({ type }: { type: IssueType }) {
  return <span className={`${pill} ${typeClass[type]}`}>{typeLabel[type]}</span>
}

export function LabelChip({ label }: { label: Label }) {
  return (
    <span className={pill} style={{ backgroundColor: label.color, color: readableTextColor(label.color) }}>
      {label.name}
    </span>
  )
}