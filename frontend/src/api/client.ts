import type { AuthResponse } from './types'

export class ApiError extends Error {
  status: number
  fieldErrors: Record<string, string>

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

export function getErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status >= 500) {
      return 'The server is unavailable or had a problem. Please try again.'
    }
    return error.message
  }
  if (error instanceof TypeError) {
    return 'Cannot reach the server. Please check your connection.'
  }
  return 'Something went wrong. Please try again.'
}

// The access token lives only in memory: scripts on the page can use it, a reload
// wipes it, and it is never written to localStorage.
let accessToken: string | null = null
let sessionExpiredHandler: (() => void) | null = null

export function setAccessToken(token: string | null) {
  accessToken = token
}
export function getAccessToken(): string | null {
  return accessToken
}

export function setSessionExpiredHandler(handler: (() => void) | null) {
  sessionExpiredHandler = handler
}

// Refresh tokens rotate and work once. If two refreshes ran in parallel, the second one
// would replay an old token and the server would revoke every session. So all callers
// share one in-flight request.
let refreshInFlight: Promise<AuthResponse | null> | null = null

export function refreshSession(): Promise<AuthResponse | null> {
  if (refreshInFlight === null) {
    refreshInFlight = requestNewSession().finally(() => {
      refreshInFlight = null
    })
  }
  return refreshInFlight
}

async function requestNewSession(): Promise<AuthResponse | null> {
  // The browser attaches the HttpOnly refresh cookie by itself.
  const response = await fetch('/api/auth/refresh', { method: 'POST' })
  if (!response.ok) {
    accessToken = null
    return null
  }
  const session = (await response.json()) as AuthResponse
  accessToken = session.accessToken
  return session
}

type QueryValue = string | number | boolean | null | undefined

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  body?: unknown
  params?: Record<string, QueryValue>
  /** Pass false for login, register and logout: a 401 there is a real answer, not an expired token. */
  auth?: boolean
}

export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { method = 'GET', body, params, auth = true } = options
  const url = withQuery(path, params)

  // Headers are built inside send() so a retry picks up the freshly refreshed token.
  const send = () => {
    const headers: Record<string, string> = {}
    if (body !== undefined) {
      headers['Content-Type'] = 'application/json'
    }
    if (auth && accessToken) {
      headers.Authorization = `Bearer ${accessToken}`
    }
    return fetch(url, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  }

  let response = await send()

  if (response.status === 401 && auth) {
    const session = await refreshSession()
    if (session) {
      response = await send()
    } else {
      sessionExpiredHandler?.()
    }
  }

  return readResponse<T>(response)
}

function withQuery(path: string, params?: Record<string, QueryValue>): string {
  if (!params) {
    return path
  }
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '') {
      search.set(key, String(value))
    }
  }
  const query = search.toString()
  return query ? `${path}?${query}` : path
}

async function readResponse<T>(response: Response): Promise<T> {
  const text = await response.text()
  let data: unknown
  if (text) {
    try {
      data = JSON.parse(text)
    } catch {
      data = undefined
    }
  }

  if (!response.ok) {
    const error = (data ?? {}) as { message?: string; fieldErrors?: Record<string, string> }
    throw new ApiError(
      response.status,
      error.message ?? `Request failed (${response.status})`,
      error.fieldErrors ?? {},
    )
  }
  return data as T
}