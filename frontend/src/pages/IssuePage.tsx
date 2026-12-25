import { useState } from 'react'
import type { ReactNode } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router'
import { assignIssue, changeIssueStatus, deleteIssue, getIssue, setIssueLabels } from '../api/issues'
import type { IssueStatus } from '../api/types'
import { useAuth } from '../auth/useAuth'
import { Avatar } from '../components/Avatar'
import { ErrorMessage } from '../components/ErrorMessage'
import { LabelChip, PriorityBadge, StatusBadge, TypeBadge } from '../components/IssueBadges'
import { dangerButtonClass, secondaryButtonClass, selectClass } from '../components/styles'
import { formatDateTime, formatLocalDate, isOverdue } from '../lib/format'
import { issueStatuses, statusLabel } from '../lib/issueMeta'
import { useLabels, useMembers, useProject } from '../lib/queries'
import { atLeast } from '../lib/roles'
import { useAction } from '../lib/useAction'
import { CommentsSection } from './issue/CommentsSection'
import { IssueEditForm } from './issue/IssueEditForm'
import { useWorkspace } from './workspace/useWorkspace'

export function IssuePage() {
  const { workspaceId = '', projectId = '', number: issueNumber = '' } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { user } = useAuth()
  const [editing, setEditing] = useState(false)

  const workspace = useWorkspace(workspaceId)
  const project = useProject(workspaceId, projectId)
  const members = useMembers(workspaceId)
  const labels = useLabels(workspaceId)
  const issue = useQuery({
    queryKey: ['issue', workspaceId, projectId, issueNumber],
    queryFn: () => getIssue(workspaceId, projectId, issueNumber),
  })

  const action = useAction([
    ['issue', workspaceId, projectId, issueNumber],
    ['issues', workspaceId, projectId],
  ])

  const projectPath = `/w/${workspaceId}/projects/${projectId}`

  const remove = useMutation({
    mutationFn: () => deleteIssue(workspaceId, projectId, issueNumber),
    onSuccess: () => {
      // Leave first: refreshing the deleted issue's own query would only produce a 404.
      navigate(projectPath, { replace: true })
      void queryClient.invalidateQueries({ queryKey: ['issues', workspaceId, projectId] })
    },
  })

  const issueData = issue.data
  const projectData = project.data
  const workspaceData = workspace.data

  if (!issueData || !projectData || !workspaceData) {
    const error = issue.error ?? project.error ?? workspace.error
    if (error) {
      return (
        <div>
          <ErrorMessage error={error} />
          <Link to={projectPath} className="mt-2 inline-block text-sm font-medium text-indigo-600 hover:underline">
            ← Back to the project
          </Link>
        </div>
      )
    }
    return <p className="text-sm text-slate-500">Loading issue…</p>
  }

  const role = workspaceData.myRole
  const canWrite = atLeast(role, 'MEMBER') && !projectData.archived
  const canDelete = atLeast(role, 'ADMIN') && !projectData.archived
  const overdue = isOverdue(issueData.dueDate, issueData.status)
  const selectedLabelIds = new Set(issueData.labels.map((label) => label.id))
  const selectFieldClass = `${selectClass} w-full py-2`

  function toggleLabel(labelId: string) {
    const next = new Set(selectedLabelIds)
    if (next.has(labelId)) {
      next.delete(labelId)
    } else {
      next.add(labelId)
    }
    action.mutate(() => setIssueLabels(workspaceId, projectId, issueNumber, Array.from(next)))
  }

  function confirmDelete() {
    if (window.confirm(`Delete ${issueData?.key ?? 'this issue'}? Its comments are deleted too.`)) {
      remove.mutate()
    }
  }

  return (
    <div>
      <Link to={projectPath} className="text-sm text-slate-500 hover:text-slate-700">
        ← {projectData.key} · {projectData.name}
      </Link>

      {projectData.archived && (
        <p className="mt-3 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-800">
          This project is archived, so this issue is read-only.
        </p>
      )}

      <div className="mt-4 grid gap-8 lg:grid-cols-[1fr_18rem]">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <span className="font-mono text-sm font-semibold text-slate-500">{issueData.key}</span>
            <TypeBadge type={issueData.type} />
            <PriorityBadge priority={issueData.priority} />
          </div>

          {editing ? (
            <div className="mt-3">
              <IssueEditForm
                issue={issueData}
                workspaceId={workspaceId}
                projectId={projectId}
                onDone={() => setEditing(false)}
              />
            </div>
          ) : (
            <>
              <div className="mt-2 flex items-start justify-between gap-3">
                <h1 className="break-words text-2xl font-bold">{issueData.title}</h1>
                {canWrite && (
                  <button type="button" onClick={() => setEditing(true)} className={secondaryButtonClass}>
                    Edit
                  </button>
                )}
              </div>
              {issueData.description ? (
                <p className="mt-4 whitespace-pre-wrap break-words text-sm text-slate-800">
                  {issueData.description}
                </p>
              ) : (
                <p className="mt-4 text-sm italic text-slate-500">No description.</p>
              )}
            </>
          )}

          <CommentsSection
            workspaceId={workspaceId}
            projectId={projectId}
            number={issueNumber}
            canWrite={canWrite}
            isAdmin={atLeast(role, 'ADMIN')}
            currentUserId={user?.id}
          />
        </div>

        <aside className="h-fit rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
          <dl className="space-y-4">
            <SidebarRow label="Status">
              {canWrite ? (
                <select
                  aria-label="Status"
                  value={issueData.status}
                  disabled={action.isPending}
                                    onChange={(event) => {
                    const newStatus = event.target.value as IssueStatus
                    action.mutate(() => changeIssueStatus(workspaceId, projectId, issueNumber, newStatus))
                  }}
                  className={selectFieldClass}
                >
                  {issueStatuses.map((status) => (
                    <option key={status} value={status}>
                      {statusLabel[status]}
                    </option>
                  ))}
                </select>
              ) : (
                <StatusBadge status={issueData.status} />
              )}
            </SidebarRow>

            <SidebarRow label="Assignee">
              {canWrite ? (
                <select
                  aria-label="Assignee"
                  value={issueData.assignee?.id ?? ''}
                  disabled={action.isPending}
                                   onChange={(event) => {
                    const newAssigneeId = event.target.value || null
                    action.mutate(() => assignIssue(workspaceId, projectId, issueNumber, newAssigneeId))
                  }}
                  className={selectFieldClass}
                >
                  <option value="">Unassigned</option>
                  {(members.data ?? []).map((member) => (
                    <option key={member.userId} value={member.userId}>
                      {member.fullName}
                    </option>
                  ))}
                </select>
              ) : issueData.assignee ? (
                <span className="flex items-center gap-2">
                  <Avatar name={issueData.assignee.fullName} />
                  {issueData.assignee.fullName}
                </span>
              ) : (
                <span className="text-slate-500">Unassigned</span>
              )}
            </SidebarRow>

            <SidebarRow label="Labels">
              {canWrite ? (
                (labels.data ?? []).length === 0 ? (
                  <span className="text-slate-500">
                    No labels yet.{' '}
                    {atLeast(role, 'ADMIN') && (
                      <Link to={`/w/${workspaceId}/labels`} className="font-medium text-indigo-600 hover:underline">
                        Create some
                      </Link>
                    )}
                  </span>
                ) : (
                  <ul className="space-y-1.5">
                    {(labels.data ?? []).map((label) => (
                      <li key={label.id}>
                        <label className="flex cursor-pointer items-center gap-2">
                          <input
                            type="checkbox"
                            checked={selectedLabelIds.has(label.id)}
                            disabled={action.isPending}
                            onChange={() => toggleLabel(label.id)}
                          />
                          <LabelChip label={label} />
                        </label>
                      </li>
                    ))}
                  </ul>
                )
              ) : issueData.labels.length > 0 ? (
                <span className="flex flex-wrap gap-1.5">
                  {issueData.labels.map((label) => (
                    <LabelChip key={label.id} label={label} />
                  ))}
                </span>
              ) : (
                <span className="text-slate-500">None</span>
              )}
            </SidebarRow>

            <SidebarRow label="Due date">
              {issueData.dueDate ? (
                <span className={overdue ? 'font-medium text-red-600' : ''}>
                  {formatLocalDate(issueData.dueDate)}
                  {overdue && ' (overdue)'}
                </span>
              ) : (
                <span className="text-slate-500">None</span>
              )}
            </SidebarRow>

            <SidebarRow label="Reporter">
              <span className="flex items-center gap-2">
                <Avatar name={issueData.reporter.fullName} />
                {issueData.reporter.fullName}
              </span>
            </SidebarRow>

            <SidebarRow label="Created">{formatDateTime(issueData.createdAt)}</SidebarRow>
            <SidebarRow label="Updated">{formatDateTime(issueData.updatedAt)}</SidebarRow>
          </dl>

          <ErrorMessage error={action.error ?? remove.error} />

          {canDelete && (
            <button
              type="button"
              disabled={remove.isPending}
              onClick={confirmDelete}
              className={`${dangerButtonClass} mt-5 w-full`}
            >
              {remove.isPending ? 'Deleting…' : 'Delete issue'}
            </button>
          )}
        </aside>
      </div>
    </div>
  )
}

function SidebarRow({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div>
      <dt className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</dt>
      <dd className="mt-1 text-sm text-slate-900">{children}</dd>
    </div>
  )
}