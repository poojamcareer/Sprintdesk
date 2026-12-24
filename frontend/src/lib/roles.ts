import type { WorkspaceRole } from '../api/types'

// These rules mirror the backend (WorkspaceRole and MemberService) so the UI can hide
// buttons you cannot use. They are a courtesy: the server enforces the real rules.
const rank: Record<WorkspaceRole, number> = {
  VIEWER: 1,
  MEMBER: 2,
  ADMIN: 3,
  OWNER: 4,
}

export function atLeast(role: WorkspaceRole, minimum: WorkspaceRole): boolean {
  return rank[role] >= rank[minimum]
}

export function outranks(role: WorkspaceRole, other: WorkspaceRole): boolean {
  return rank[role] > rank[other]
}

/** Roles an actor may hand out: strictly below their own, and never OWNER. */
export function grantableRoles(actor: WorkspaceRole): WorkspaceRole[] {
  const grantable: WorkspaceRole[] = ['ADMIN', 'MEMBER', 'VIEWER']
  return grantable.filter((role) => outranks(actor, role))
}

export const roleBadgeClass: Record<WorkspaceRole, string> = {
  OWNER: 'bg-indigo-100 text-indigo-700',
  ADMIN: 'bg-sky-100 text-sky-700',
  MEMBER: 'bg-emerald-100 text-emerald-700',
  VIEWER: 'bg-slate-100 text-slate-600',
}