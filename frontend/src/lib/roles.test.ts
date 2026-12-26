import { describe, expect, it } from 'vitest'
import { atLeast, grantableRoles, outranks } from './roles'

describe('roles', () => {
  it('atLeast compares ranks', () => {
    expect(atLeast('ADMIN', 'MEMBER')).toBe(true)
    expect(atLeast('MEMBER', 'MEMBER')).toBe(true)
    expect(atLeast('VIEWER', 'MEMBER')).toBe(false)
  })

  it('outranks is strict', () => {
    expect(outranks('OWNER', 'ADMIN')).toBe(true)
    expect(outranks('ADMIN', 'ADMIN')).toBe(false)
    expect(outranks('MEMBER', 'ADMIN')).toBe(false)
  })

  it('grantableRoles never includes OWNER or the actor own rank', () => {
    expect(grantableRoles('OWNER')).toEqual(['ADMIN', 'MEMBER', 'VIEWER'])
    expect(grantableRoles('ADMIN')).toEqual(['MEMBER', 'VIEWER'])
    expect(grantableRoles('MEMBER')).toEqual(['VIEWER'])
    expect(grantableRoles('VIEWER')).toEqual([])
  })
})