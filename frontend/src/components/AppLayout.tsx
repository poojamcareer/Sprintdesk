import { Link, Outlet } from 'react-router'
import { useAuth } from '../auth/useAuth'
import { useRealtime } from '../realtime/useRealtime'
import type { RealtimeStatus } from '../realtime/useRealtime'
import { secondaryButtonClass } from './styles'
import { NotificationBell } from './NotificationBell'

const statusText: Record<RealtimeStatus, string> = {
  connecting: 'Connecting…',
  live: 'Live',
  offline: 'Offline, retrying…',
}

const dotClass: Record<RealtimeStatus, string> = {
  connecting: 'bg-amber-400',
  live: 'bg-emerald-500',
  offline: 'bg-red-500',
}

export function AppLayout() {
  const { user, logout } = useAuth()
  const realtime = useRealtime()

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <a
        href="#main"
        className="sr-only focus:not-sr-only focus:absolute focus:left-3 focus:top-3 focus:z-50 focus:rounded-md focus:bg-white focus:px-3 focus:py-2 focus:text-sm focus:font-medium focus:text-indigo-700 focus:shadow-lg"
      >
        Skip to main content
      </a>
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-4 py-3">
          <Link to="/" className="text-lg font-semibold text-indigo-600">
            SprintDesk
          </Link>
          <div className="flex items-center gap-4 text-sm">
            <span role="status" title="Real-time updates" className="flex items-center gap-1.5 text-xs text-slate-500">
              <span aria-hidden="true" className={`h-2 w-2 rounded-full ${dotClass[realtime]}`} />
              {statusText[realtime]}
            </span>
            <NotificationBell />
            <span className="text-slate-600">{user?.fullName}</span>
            <button type="button" onClick={() => void logout()} className={secondaryButtonClass}>
              Log out
            </button>
          </div>
        </div>
      </header>
      <main id="main" tabIndex={-1} className="mx-auto max-w-5xl px-4 py-8 focus:outline-none">
        <Outlet />
      </main>
    </div>
  )
}