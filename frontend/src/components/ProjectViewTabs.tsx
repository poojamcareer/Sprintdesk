import { NavLink } from 'react-router'

interface ProjectViewTabsProps {
  workspaceId: string
  projectId: string
}

const tabClass = ({ isActive }: { isActive: boolean }) =>
  `rounded-md px-3 py-1.5 text-sm font-medium ${
    isActive ? 'bg-indigo-100 text-indigo-700' : 'text-slate-600 hover:bg-slate-100'
  }`

export function ProjectViewTabs({ workspaceId, projectId }: ProjectViewTabsProps) {
  const base = `/w/${workspaceId}/projects/${projectId}`

  return (
    <nav aria-label="Project views" className="mt-4 flex gap-1">
      <NavLink to={base} end className={tabClass}>
        List
      </NavLink>
      <NavLink to={`${base}/board`} className={tabClass}>
        Board
      </NavLink>
    </nav>
  )
}