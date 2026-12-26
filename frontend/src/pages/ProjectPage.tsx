import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link, useParams, useSearchParams } from 'react-router'
import { listIssues } from '../api/issues'
import type { Issue } from '../api/types'
import { Avatar } from '../components/Avatar'
import { ErrorMessage } from '../components/ErrorMessage'
import { LabelChip, PriorityBadge, StatusBadge, TypeBadge } from '../components/IssueBadges'
import { Pagination } from '../components/Pagination'
import { primaryButtonClass } from '../components/styles'
import { formatLocalDate, isOverdue } from '../lib/format'
import { useLabels, useMembers, useProject } from '../lib/queries'
import { atLeast } from '../lib/roles'
import { CreateIssueForm } from './project/CreateIssueForm'
import { IssueFilters } from './project/IssueFilters'
import { parseIssueQuery } from './project/issueQuery'
import { useWorkspace } from './workspace/useWorkspace'
import { ProjectViewTabs } from '../components/ProjectViewTabs.tsx'

const filterKeys = ['status', 'priority', 'type', 'assignee', 'label', 'q']

export function ProjectPage() {
  const { workspaceId = '', projectId = '' } = useParams()
  const [searchParams, setSearchParams] = useSearchParams()
  const [creating, setCreating] = useState(false)

  const workspace = useWorkspace(workspaceId)
  const project = useProject(workspaceId, projectId)
  const members = useMembers(workspaceId)
  const labels = useLabels(workspaceId)

  const query = parseIssueQuery(searchParams)
  const issues = useQuery({
    queryKey: ['issues', workspaceId, projectId, query],
    queryFn: () => listIssues(workspaceId, projectId, query),
    placeholderData: keepPreviousData,
    enabled: project.isSuccess,
  })

  /** Writes filters, search, sort and page into the address bar. Any change except "page" goes back to page 1. */
  function updateParams(changes: Record<string, string | undefined>) {
    setSearchParams((previous) => {
      const next = new URLSearchParams(previous)
      for (const [key, value] of Object.entries(changes)) {
        if (value) {
          next.set(key, value)
        } else {
          next.delete(key)
        }
      }
      if (!('page' in changes)) {
        next.delete('page')
      }
      return next
    })
  }

  const projectData = project.data
  const workspaceData = workspace.data

  if (!projectData || !workspaceData) {
    const error = project.error ?? workspace.error
    if (error) {
      return (
        <div>
          <ErrorMessage error={error} />
          <Link to="/" className="mt-2 inline-block text-sm font-medium text-indigo-600 hover:underline">
            ← Back to your workspaces
          </Link>
        </div>
      )
    }
    return <p className="text-sm text-slate-500">Loading project…</p>
  }

  const canWrite = atLeast(workspaceData.myRole, 'MEMBER') && !projectData.archived
  const hasFilters = filterKeys.some((key) => searchParams.get(key))

  return (
    <div>
      <Link to={`/w/${workspaceId}/projects`} className="text-sm text-slate-500 hover:text-slate-700">
        ← {workspaceData.name}
      </Link>

      <div className="mt-2 flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <div className="flex items-center gap-2">
            <span className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs font-semibold text-slate-700">
              {projectData.key}
            </span>
            <h1 className="truncate text-2xl font-bold">{projectData.name}</h1>
            {projectData.archived && (
              <span className="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-medium text-amber-700">
                Archived
              </span>
            )}
          </div>
          {projectData.description && <p className="mt-1 text-sm text-slate-600">{projectData.description}</p>}
        </div>
        {canWrite && (
          <button type="button" onClick={() => setCreating((open) => !open)} className={primaryButtonClass}>
            {creating ? 'Close' : 'New issue'}
          </button>
        )}
      </div>

      {projectData.archived && (
        <p className="mt-4 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-800">
          This project is archived, so its issues are read-only.
        </p>
      )}
            <ProjectViewTabs workspaceId={workspaceId} projectId={projectId} />

      {creating && canWrite && (
        <CreateIssueForm
          workspaceId={workspaceId}
          projectId={projectId}
          members={members.data ?? []}
          onCancel={() => setCreating(false)}
        />
      )}

      <IssueFilters
        params={searchParams}
        members={members.data ?? []}
        labels={labels.data ?? []}
        onChange={updateParams}
      />

      <div className="mt-6">
        {issues.isPending && <p className="text-sm text-slate-500">Loading issues…</p>}
        <ErrorMessage error={issues.error} />

        {issues.isSuccess && issues.data.content.length === 0 && (
          <div className="rounded-lg border border-dashed border-slate-300 bg-white p-8 text-center">
            <p className="font-medium">{hasFilters ? 'No issues match these filters' : 'No issues yet'}</p>
            <p className="mt-1 text-sm text-slate-600">
              {hasFilters
                ? 'Try removing a filter or searching for something else.'
                : canWrite
                  ? 'Create the first issue with the New issue button.'
                  : 'Issues will show up here once someone creates them.'}
            </p>
          </div>
        )}

        {issues.isSuccess && issues.data.content.length > 0 && (
          <>
            <ul
              className={`divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white shadow-sm ${
                issues.isPlaceholderData ? 'opacity-60' : ''
              }`}
            >
              {issues.data.content.map((issue) => (
                <IssueRow key={issue.id} issue={issue} workspaceId={workspaceId} projectId={projectId} />
              ))}
            </ul>
            <Pagination
              page={issues.data.page}
              totalPages={issues.data.totalPages}
              totalElements={issues.data.totalElements}
              noun="issue"
              onPageChange={(page) => updateParams({ page: page > 0 ? String(page) : undefined })}
            />
          </>
        )}
      </div>
    </div>
  )
}

interface IssueRowProps {
  issue: Issue
  workspaceId: string
  projectId: string
}

function IssueRow({ issue, workspaceId, projectId }: IssueRowProps) {
  const overdue = isOverdue(issue.dueDate, issue.status)

  return (
    <li className="flex flex-wrap items-center gap-x-3 gap-y-2 px-4 py-3">
      <span className="w-20 shrink-0 font-mono text-xs font-semibold text-slate-500">{issue.key}</span>
      <Link
        to={`/w/${workspaceId}/projects/${projectId}/issues/${issue.number}`}
        className="min-w-0 flex-1 truncate font-medium text-slate-900 hover:text-indigo-600"
      >
        {issue.title}
      </Link>
      <div className="flex flex-wrap items-center gap-2">
        <TypeBadge type={issue.type} />
        <PriorityBadge priority={issue.priority} />
        <StatusBadge status={issue.status} />
        {issue.labels.map((label) => (
          <LabelChip key={label.id} label={label} />
        ))}
      </div>
      <div className="flex items-center gap-3 text-xs text-slate-500">
        {issue.dueDate && (
          <span className={overdue ? 'font-medium text-red-600' : ''}>
            Due {formatLocalDate(issue.dueDate)}
          </span>
        )}
        {issue.assignee ? (
          <span className="flex items-center gap-1">
            <Avatar name={issue.assignee.fullName} />
            <span className="hidden sm:inline">{issue.assignee.fullName}</span>
          </span>
        ) : (
          <span>Unassigned</span>
        )}
      </div>
    </li>
  )
}