import { screen } from '@testing-library/react'
import { Route, Routes } from 'react-router'
import { describe, expect, it } from 'vitest'
import type { Member, WorkspaceRole } from '../../api/types'
import { mockFetch } from '../../test/mockApi'
import { renderApp } from '../../test/render'
import { MembersTab } from './MembersTab'

const me = { id: 'u1', email: 'demo@example.com', fullName: 'Demo User', emailVerified: false, createdAt: '2026-12-24T00:00:00Z' }
const session = { accessToken: 'token-1', tokenType: 'Bearer', expiresIn: 900, user: me }
const joinedAt = '2026-12-01T00:00:00Z'

function setup(myRole: WorkspaceRole) {
  const members: Member[] = [
    { userId: 'u0', email: 'olivia@example.com', fullName: 'Olivia Owner', role: 'OWNER', joinedAt },
    { userId: 'u1', email: me.email, fullName: me.fullName, role: myRole, joinedAt },
    { userId: 'u2', email: 'mia@example.com', fullName: 'Mia Member', role: 'MEMBER', joinedAt },
  ]
  const fetchMock = mockFetch({
    'POST /api/auth/refresh': { body: session },
    'GET /api/workspaces/w1': {
      body: { id: 'w1', name: 'Acme', slug: 'acme', myRole, createdAt: joinedAt },
    },
    'GET /api/workspaces/w1/members': { body: members },
    'GET /api/workspaces/w1/invitations': { body: [] },
  })

  renderApp(
    <Routes>
      <Route path="/w/:workspaceId/members" element={<MembersTab />} />
    </Routes>,
    '/w/w1/members',
  )
  return fetchMock
}

describe('MembersTab', () => {
  it('lets an admin manage members below their rank, and invite people', async () => {
    setup('ADMIN')

    await screen.findByText('(you)')
    expect(await screen.findByText('Invite people')).toBeInTheDocument()

    expect(screen.getByLabelText('Role of Mia Member')).toHaveValue('MEMBER')
    expect(screen.queryByLabelText('Role of Olivia Owner')).not.toBeInTheDocument() // cannot touch the owner
    expect(screen.queryByLabelText('Role of Demo User')).not.toBeInTheDocument() // nor themselves
    expect(screen.getAllByRole('button', { name: 'Remove' })).toHaveLength(1) // only Mia
  })

  it('shows a viewer the member list without any management controls', async () => {
    const fetchMock = setup('VIEWER')

    await screen.findByText('Mia Member')

    expect(screen.queryByText('Invite people')).not.toBeInTheDocument()
    expect(screen.queryByLabelText(/^Role of /)).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Remove' })).not.toBeInTheDocument()
    expect(fetchMock.mock.calls.some(([input]) => String(input).includes('/invitations'))).toBe(false)
  })
})