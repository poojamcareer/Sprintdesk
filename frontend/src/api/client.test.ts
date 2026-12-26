import { describe, expect, it, vi } from 'vitest'
import { mockFetch } from '../test/mockApi'

const session = {
  accessToken: 'new-token',
  tokenType: 'Bearer',
  expiresIn: 900,
  user: { id: 'u1', email: 'demo@example.com', fullName: 'Demo User', emailVerified: false, createdAt: '2026-12-24T00:00:00Z' },
}

/** The client keeps its token in module state, so every test gets a fresh copy. */
async function loadClient() {
  vi.resetModules()
  return import('./client')
}

describe('api client', () => {
  it('sends the bearer token and parses the JSON answer', async () => {
    const fetchMock = mockFetch({ 'GET /api/things': { body: { ok: true } } })
    const client = await loadClient()
    client.setAccessToken('abc')

    await expect(client.api('/api/things')).resolves.toEqual({ ok: true })
    expect(fetchMock.mock.calls[0]?.[1]?.headers).toMatchObject({ Authorization: 'Bearer abc' })
  })

  it('builds the query string and skips empty values', async () => {
    const fetchMock = mockFetch({ 'GET /api/things': { body: [] } })
    const client = await loadClient()

    await client.api('/api/things', { params: { a: 1, b: '', c: undefined, d: true } })

    expect(fetchMock.mock.calls[0]?.[0]).toBe('/api/things?a=1&d=true')
  })

  it('turns an error answer into an ApiError with field errors', async () => {
    mockFetch({
      'POST /api/auth/register': {
        status: 400,
        body: { message: 'Validation failed', fieldErrors: { email: 'Email must be valid' } },
      },
    })
    const client = await loadClient()

    const error = (await client
      .api('/api/auth/register', { method: 'POST', body: {}, auth: false })
      .catch((caught: unknown) => caught)) as InstanceType<typeof client.ApiError>

    expect(error).toBeInstanceOf(client.ApiError)
    expect(error.status).toBe(400)
    expect(error.message).toBe('Validation failed')
    expect(error.fieldErrors).toEqual({ email: 'Email must be valid' })
  })

  it('refreshes the session once and retries when the access token expired', async () => {
    let attempts = 0
    const fetchMock = mockFetch({
      'GET /api/things': () => (attempts++ === 0 ? { status: 401 } : { body: { ok: true } }),
      'POST /api/auth/refresh': { body: session },
    })
    const client = await loadClient()
    client.setAccessToken('old-token')

    await expect(client.api('/api/things')).resolves.toEqual({ ok: true })

    expect(fetchMock.mock.calls.map(([input]) => String(input))).toEqual([
      '/api/things',
      '/api/auth/refresh',
      '/api/things',
    ])
    expect(fetchMock.mock.calls[2]?.[1]?.headers).toMatchObject({ Authorization: 'Bearer new-token' })
  })

  it('shares ONE refresh between parallel requests (rotated tokens work only once)', async () => {
    let attempts = 0
    const fetchMock = mockFetch({
      // The first three requests all fail with 401; the retries succeed.
      'GET /api/things': () => (attempts++ < 3 ? { status: 401 } : { body: { ok: true } }),
      'POST /api/auth/refresh': async () => {
        await new Promise((resolve) => setTimeout(resolve, 20)) // keep the refresh in flight
        return { body: session }
      },
    })
    const client = await loadClient()
    client.setAccessToken('old-token')

    const results = await Promise.all([client.api('/api/things'), client.api('/api/things'), client.api('/api/things')])

    expect(results).toEqual([{ ok: true }, { ok: true }, { ok: true }])
    const refreshes = fetchMock.mock.calls.filter(([input]) => input === '/api/auth/refresh')
    expect(refreshes).toHaveLength(1)
  })

  it('does not try to refresh when auth is false (a failed login is a real answer)', async () => {
    const fetchMock = mockFetch({
      'POST /api/auth/login': { status: 401, body: { message: 'Invalid email or password' } },
    })
    const client = await loadClient()

    await expect(
      client.api('/api/auth/login', { method: 'POST', body: {}, auth: false }),
    ).rejects.toThrow('Invalid email or password')
    expect(fetchMock).toHaveBeenCalledTimes(1)
  })

  it('signals that the session expired when the refresh itself fails', async () => {
    mockFetch({
      'GET /api/things': { status: 401 },
      'POST /api/auth/refresh': { status: 401 },
    })
    const client = await loadClient()
    const onExpired = vi.fn()
    client.setSessionExpiredHandler(onExpired)

    await expect(client.api('/api/things')).rejects.toThrow('Request failed (401)')
    expect(onExpired).toHaveBeenCalledTimes(1)
  })

  it('getErrorMessage hides server details for 5xx and explains network failures', async () => {
    const client = await loadClient()

    expect(client.getErrorMessage(new client.ApiError(400, 'Bad title'))).toBe('Bad title')
    expect(client.getErrorMessage(new client.ApiError(503, 'stack trace here'))).toContain('unavailable')
    expect(client.getErrorMessage(new TypeError('Failed to fetch'))).toContain('Cannot reach the server')
    expect(client.getErrorMessage('???')).toContain('Something went wrong')
  })
})