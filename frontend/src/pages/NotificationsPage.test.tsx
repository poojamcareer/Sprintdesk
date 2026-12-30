import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router'
import { describe, expect, it } from 'vitest'
import type { AppNotification, Page } from '../api/types'
import { mockFetch } from '../test/mockApi'
import { renderApp } from '../test/render'
import { NotificationsPage } from './NotificationsPage'

const me = { id: 'u1', email: 'demo@example.com', fullName: 'Demo User', emailVerified: false, createdAt: '2026-12-30T00:00:00Z' }
const session = { accessToken: 'token-1', tokenType: 'Bearer', expiresIn: 900, user: me }

function notification(overrides: Partial<AppNotification>): AppNotification {
  return {
    id: 'n1',
    type: 'ISSUE_ASSIGNED',
    detail: null,
    workspaceId: 'w1',
    workspaceName: 'Acme',
    projectId: 'p1',
    issueNumber: 1,
    issueKey: 'WEB-1',
    issueTitle: 'Fix login',
    actor: { id: 'u2', fullName: 'Alice Admin', email: 'alice@example.com' },
    read: false,
    createdAt: '2026-12-30T10:00:00Z',
    ...overrides,
  }
}

function pageOf(items: AppNotification[]): Page<AppNotification> {
  return { content: items, page: 0, size: 20, totalElements: items.length, totalPages: 1 }
}

function renderPage() {
  renderApp(
    <Routes>
      <Route path="/notifications" element={<NotificationsPage />} />
    </Routes>,
    '/notifications',
  )
}

function postsTo(fetchMock: ReturnType<typeof mockFetch>, url: string) {
  return fetchMock.mock.calls.some(([input, init]) => String(input) === url && init?.method === 'POST')
}

describe('NotificationsPage', () => {
  it('describes each notification, marks unread ones, and links to the issue', async () => {
    mockFetch({
      'POST /api/auth/refresh': { body: session },
      'GET /api/notifications': {
        body: pageOf([
          notification({ id: 'n1' }),
          notification({ id: 'n2', type: 'COMMENT_ADDED', read: true, issueNumber: 2, issueKey: 'WEB-2', issueTitle: 'Dark mode' }),
        ]),
      },
      'GET /api/notifications/unread-count': { body: { count: 1 } },
    })
    renderPage()

    expect(await screen.findByText('Alice Admin assigned you WEB-1: Fix login')).toBeInTheDocument()
    expect(screen.getByText('Alice Admin commented on WEB-2: Dark mode')).toBeInTheDocument()
    expect(screen.getAllByText('Unread:')).toHaveLength(1) // only the unread one
    expect(screen.getByRole('link', { name: /assigned you WEB-1/ })).toHaveAttribute(
      'href',
      '/w/w1/projects/p1/issues/1',
    )
  })

  it('marks a notification as read when you open it', async () => {
    const fetchMock = mockFetch({
      'POST /api/auth/refresh': { body: session },
      'GET /api/notifications': { body: pageOf([notification({ id: 'n1' })]) },
      'GET /api/notifications/unread-count': { body: { count: 1 } },
      'POST /api/notifications/n1/read': { status: 204 },
    })
    const user = userEvent.setup()
    renderPage()

    await user.click(await screen.findByRole('link', { name: /assigned you WEB-1/ }))

    await waitFor(() => expect(postsTo(fetchMock, '/api/notifications/n1/read')).toBe(true))
  })

  it('marks everything as read with one click', async () => {
    const fetchMock = mockFetch({
      'POST /api/auth/refresh': { body: session },
      'GET /api/notifications': { body: pageOf([notification({ id: 'n1' }), notification({ id: 'n2', issueNumber: 2 })]) },
      'GET /api/notifications/unread-count': { body: { count: 2 } },
      'POST /api/notifications/read-all': { status: 204 },
    })
    const user = userEvent.setup()
    renderPage()

    const button = await screen.findByRole('button', { name: 'Mark all as read' })
    await waitFor(() => expect(button).toBeEnabled())
    await user.click(button)

    await waitFor(() => expect(postsTo(fetchMock, '/api/notifications/read-all')).toBe(true))
  })

  it('shows an empty state and disables mark-all when there is nothing', async () => {
    mockFetch({
      'POST /api/auth/refresh': { body: session },
      'GET /api/notifications': { body: pageOf([]) },
      'GET /api/notifications/unread-count': { body: { count: 0 } },
    })
    renderPage()

    expect(await screen.findByText('No notifications')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Mark all as read' })).toBeDisabled()
  })
})