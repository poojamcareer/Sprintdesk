import type { IssueStatus } from '../api/types'

export function formatDateTime(iso: string): string {
  return new Date(iso).toLocaleString()
}

/** Due dates are plain dates (2027-03-01). Build the date locally so no timezone shifts the day. */
export function formatLocalDate(date: string): string {
  const parts = date.split('-').map(Number)
  const year = parts[0] ?? 1970
  const month = parts[1] ?? 1
  const day = parts[2] ?? 1
  return new Date(year, month - 1, day).toLocaleDateString()
}

export function isOverdue(dueDate: string | null | undefined, status: IssueStatus): boolean {
  if (!dueDate || status === 'DONE') {
    return false
  }
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return dueDate < `${now.getFullYear()}-${month}-${day}`
}

export function initials(fullName: string): string {
  const parts = fullName.trim().split(/\s+/).filter(Boolean)
  const first = parts[0]?.[0] ?? '?'
  const last = parts.length > 1 ? (parts[parts.length - 1]?.[0] ?? '') : ''
  return (first + last).toUpperCase()
}