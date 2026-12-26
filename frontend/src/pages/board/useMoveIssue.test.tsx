import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { describe, expect, it } from 'vitest'
import type { Issue, Page } from '../../api/types'
import { mockFetch } from '../../test/mockApi'
import { useMoveIssue } from './useMoveIssue'

const boardKey = ['issues', 'w1', 'p1', 'board']
const statusRoute = 'PATCH /api/workspaces/w1/projects/p1/issues/1/status'

function makeIssue(number: number, status: Issue['status']): Issue {
  return {
    id: `id-${number}`,
    key: `WEB-${number}`,
    number,
    projectId: 'p1',
    title: `Issue ${number}`,
    description: null,
    type: 'TASK',
    priority: 'MEDIUM',
    status,
    assignee: null,
    reporter: { id: 'u1', fullName: 'Demo User', email: 'demo@example.com' },
    labels: [],
    dueDate: null,
    createdAt: '2026-12-24T00:00:00Z',
    updatedAt: '2026-12-24T00:00:00Z',
  }
}

/** A cache that already holds a board with two issues in "To do". */
function seededClient() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
  const page: Page<Issue> = {
    content: [makeIssue(1, 'TODO'), makeIssue(2, 'TODO')],
    page: 0,
    size: 100,
    totalElements: 2,
    totalPages: 1,
  }
  queryClient.setQueryData(boardKey, page)
  return queryClient
}

function statuses(queryClient: QueryClient) {
  return queryClient.getQueryData<Page<Issue>>(boardKey)?.content.map((issue) => issue.status)
}

function setup() {
  const queryClient = seededClient()
  const wrapper = ({ children }: { children: ReactNode }) => (
    <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  )
  const { result } = renderHook(() => useMoveIssue('w1', 'p1', boardKey), { wrapper })
  return { queryClient, result }
}

describe('useMoveIssue', () => {
  it('moves the card in the cache before the server has answered', async () => {
    let release: () => void = () => {}
    const gate = new Promise<void>((resolve) => {
      release = resolve
    })
    mockFetch({
      [statusRoute]: async () => {
        await gate // the "server" stays silent until we say so
        return { body: {} }
      },
    })
    const { queryClient, result } = setup()

    act(() => {
      result.current.mutate({ number: 1, status: 'DONE' })
    })

    await waitFor(() => expect(statuses(queryClient)).toEqual(['DONE', 'TODO'])) // changed, and only issue 1
    expect(result.current.isSuccess).toBe(false) // the server has not answered yet

    release()
    await waitFor(() => expect(result.current.isSuccess).toBe(true))
    expect(statuses(queryClient)).toEqual(['DONE', 'TODO'])
  })

  it('puts the card back when the server refuses', async () => {
    mockFetch({
      [statusRoute]: { status: 403, body: { message: 'You do not have permission to perform this action' } },
    })
    const { queryClient, result } = setup()

    act(() => {
      result.current.mutate({ number: 1, status: 'DONE' })
    })

    await waitFor(() => expect(result.current.isError).toBe(true))
    expect(statuses(queryClient)).toEqual(['TODO', 'TODO']) // rolled back
  })
})