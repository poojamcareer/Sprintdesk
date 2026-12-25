import { Link, NavLink, Outlet, useParams } from 'react-router'
import { getErrorMessage } from '../api/client'
import { RoleBadge } from '../components/RoleBadge'
import { useWorkspace } from './workspace/useWorkspace'

const tabs = [
  { to: 'projects', label: 'Projects' },
  { to: 'members', label: 'Members' },
  { to: 'labels', label: 'Labels' },
  { to: 'settings', label: 'Settings' },
]
export function WorkspacePage() {
  const { workspaceId = '' } = useParams()
  const workspace = useWorkspace(workspaceId)

  if (workspace.isPending) {
    return <p className="text-sm text-slate-500">Loading workspace…</p>
  }

  if (workspace.isError) {
    return (
      <div>
        <p role="alert" className="text-sm text-red-600">
          {getErrorMessage(workspace.error)}
        </p>
        <Link to="/" className="mt-2 inline-block text-sm font-medium text-indigo-600 hover:underline">
          ← Back to your workspaces
        </Link>
      </div>
    )
  }

  return (
    <div>
      <Link to="/" className="text-sm text-slate-500 hover:text-slate-700">
        ← All workspaces
      </Link>
      <div className="mt-2 flex items-center gap-3">
        <h1 className="text-2xl font-bold">{workspace.data.name}</h1>
        <RoleBadge role={workspace.data.myRole} />
      </div>

      <nav className="mt-6 flex gap-1 border-b border-slate-200">
        {tabs.map((tab) => (
          <NavLink
            key={tab.to}
            to={tab.to}
            className={({ isActive }) =>
              `-mb-px border-b-2 px-4 py-2 text-sm font-medium ${
                isActive
                  ? 'border-indigo-600 text-indigo-600'
                  : 'border-transparent text-slate-600 hover:text-slate-900'
              }`
            }
          >
            {tab.label}
          </NavLink>
        ))}
      </nav>

      <div className="mt-6">
        <Outlet />
      </div>
    </div>
  )
}