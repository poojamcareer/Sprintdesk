import type { WorkspaceRole } from '../api/types'
import { roleBadgeClass } from '../lib/roles'

export function RoleBadge({ role }: { role: WorkspaceRole }) {
  return (
    <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${roleBadgeClass[role]}`}>
      {role}
    </span>
  )
}