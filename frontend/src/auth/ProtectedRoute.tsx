import { Navigate, Outlet, useLocation } from 'react-router'
import { FullPageMessage } from '../components/FullPageMessage.tsx'
import { useAuth } from './useAuth'

export function ProtectedRoute() {
  const { status } = useAuth()
  const location = useLocation()

  if (status === 'loading') {
    return <FullPageMessage text="Loading…" />
  }
  if (status === 'anonymous') {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />
  }
  return <Outlet />
}