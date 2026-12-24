import { useCallback, useEffect, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import * as authApi from '../api/auth'
import { refreshSession, setAccessToken, setSessionExpiredHandler } from '../api/client'
import type { User } from '../api/types'
import { AuthContext } from './useAuth'
import type { AuthContextValue, AuthStatus } from './useAuth'

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const [user, setUser] = useState<User | null>(null)
  const [status, setStatus] = useState<AuthStatus>('loading')

  const signOutLocally = useCallback(() => {
    setAccessToken(null)
    setUser(null)
    setStatus('anonymous')
    queryClient.clear()
  }, [queryClient])

  // A page load wipes the in-memory token, so ask the server for a new one
  // using the HttpOnly refresh cookie.
  useEffect(() => {
    let cancelled = false
    refreshSession()
      .then((session) => {
        if (cancelled) {
          return
        }
        if (session) {
          setUser(session.user)
          setStatus('authenticated')
        } else {
          setStatus('anonymous')
        }
      })
      .catch(() => {
        if (!cancelled) {
          setStatus('anonymous')
        }
      })
    return () => {
      cancelled = true
    }
  }, [])

  // If a refresh fails in the middle of a session, the API client tells us to sign out.
  useEffect(() => {
    setSessionExpiredHandler(signOutLocally)
    return () => setSessionExpiredHandler(null)
  }, [signOutLocally])

  const login = useCallback(async (email: string, password: string) => {
    const session = await authApi.login(email, password)
    setAccessToken(session.accessToken)
    setUser(session.user)
    setStatus('authenticated')
  }, [])

  const register = useCallback(
    async (fullName: string, email: string, password: string) => {
      await authApi.register(fullName, email, password)
      await login(email, password)
    },
    [login],
  )

  const logout = useCallback(async () => {
    try {
      await authApi.logout()
    } catch {
      // The cookie may already be gone. Sign out locally either way.
    }
    signOutLocally()
  }, [signOutLocally])

  const value = useMemo<AuthContextValue>(
    () => ({ user, status, login, register, logout }),
    [user, status, login, register, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}