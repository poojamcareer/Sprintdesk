import { describe, expect, it, vi } from 'vitest'
import { formatLocalDate, initials, isOverdue } from './format'

describe('initials', () => {
  it('uses the first and last name', () => {
    expect(initials('Pooja Muniyandi')).toBe('PM')
    expect(initials('Ada   Byron  Lovelace')).toBe('AL')
  })

  it('handles a single name', () => {
    expect(initials('  madonna ')).toBe('M')
  })

  it('falls back for an empty name', () => {
    expect(initials('   ')).toBe('?')
  })
})

describe('isOverdue', () => {
  it('is true only for past due dates on unfinished issues', () => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date(2026, 11, 24, 12, 0, 0)) // 24 December 2026, local time

    expect(isOverdue('2026-12-23', 'TODO')).toBe(true)
    expect(isOverdue('2026-12-24', 'TODO')).toBe(false) // due today is not overdue
    expect(isOverdue('2026-12-25', 'TODO')).toBe(false)
    expect(isOverdue('2026-12-23', 'DONE')).toBe(false) // finished work is never overdue
    expect(isOverdue(null, 'TODO')).toBe(false)
    expect(isOverdue(undefined, 'TODO')).toBe(false)
  })
})

describe('formatLocalDate', () => {
  it('builds the date locally, so no timezone shifts the day', () => {
    expect(formatLocalDate('2027-03-01')).toBe(new Date(2027, 2, 1).toLocaleDateString())
  })
})