import { vi } from 'vitest'

export interface MockReply {
  status?: number
  body?: unknown
}

export type MockHandler = MockReply | ((request: { body: unknown }) => MockReply | Promise<MockReply>)

/** Replaces fetch with a tiny router. Keys look like "POST /api/auth/login". */
export function mockFetch(routes: Record<string, MockHandler>) {
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const target = typeof input === 'string' ? input : input instanceof URL ? input.href : input.url
    const path = target.split('?')[0] ?? target
    const key = `${(init?.method ?? 'GET').toUpperCase()} ${path}`
    const handler = routes[key]

    if (!handler) {
      return jsonResponse(404, { message: `No mock for ${key}` })
    }
    const body = typeof init?.body === 'string' ? (JSON.parse(init.body) as unknown) : undefined
    const reply = typeof handler === 'function' ? await handler({ body }) : handler
    return jsonResponse(reply.status ?? 200, reply.body)
  })

  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function jsonResponse(status: number, body: unknown) {
  return new Response(body === undefined ? null : JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}