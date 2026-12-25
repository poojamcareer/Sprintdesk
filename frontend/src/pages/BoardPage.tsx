import { DragDropProvider, DragOverlay } from '@dnd-kit/react'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useParams, useSearchParams } from 'react-router'
import { getErrorMessage } from '../api/client'
import { changeIssueStatus, listIssues } from '../api/issues'
import type { Issue, IssueStatus, Page } from '../api/types'
import { ErrorMessage } from '../components/ErrorMessage'
import { ProjectViewTabs } from '../components/ProjectViewTabs'
import { issueStatuses } from '../lib/issueMeta'
import { useLabels, useMembers, useProject } from '../lib/queries'
import { atLeast } from '../lib/roles'
import { IssueCardBody } from './board/BoardCard'
import { BoardColumn } from './board/BoardColumn'
import { BoardFilters } from './board/BoardFilters'
import { useWorkspace } from './workspace/useWorkspace'

const BOARD_LIMIT = 100

interface MoveRequest {
  number: number
  status: IssueStatus
}

export function BoardPage() {
  const { workspaceId = '', projectId = '' } = useParams()
  const [searchParams, setSearchParams] = useSearchParams()
  const queryClient = useQueryClient()

  const workspace = useWorkspace(workspaceId)
  const project = useProject(workspaceId, projectId)
  const members = useMembers(workspaceId)
  const labels = useLabels(workspaceId)

  const assignee = searchParams.get('assignee') ?? ''
  const labelId = searchParams.get('label') ?? ''
  const q = searchParams.get('q')?.trim() ?? ''

  // Starts with the same prefix as the list queries, so refreshing ['issues', workspace, project]
  // after any change (here or on the issue page) refreshes the board too.
  const boardKey = ['issues', workspaceId, projectId, 'board', assignee, labelId, q]

  const issues = useQuery({
    queryKey: boardKey,
    queryFn: () =>
      listIssues(workspaceId, projectId, {
        assigneeId: assignee && assignee !== 'unassigned' ? assignee : undefined,
        unassigned: assignee === 'unassigned',
        labelId: labelId || undefined,
        q: q || undefined,
        page: 0,
        size: BOARD_LIMIT,
        sort: 'number',
        direction: 'desc',
      }),
    placeholderData: keepPreviousData,
    enabled: project.isSuccess,
  })

  const move = useMutation({
    mutationFn: ({ number, status }: MoveRequest) =>
      changeIssueStatus(workspaceId, projectId, number, status),

    // 1. Before the request: take a snapshot, then move the card in the cache so the UI updates at once.
    onMutate: async ({ number, status }) => {
      await queryClient.cancelQueries({ queryKey: boardKey })
      const previous = queryClient.getQueryData<Page<Issue>>(boardKey)
      queryClient.setQueryData<Page<Issue>>(boardKey, (current) =>
        current
          ? {
              ...current,
              content: current.content.map((issue) =>
                issue.number === number ? { ...issue, status } : issue,
              ),
            }
          : current,
      )
      return { previous }
    },

    // 2. If the server refused: put the snapshot back, so the card jumps to where it was.
    onError: (_error, _request, context) => {
      if (context?.previous) {
        queryClient.setQueryData(boardKey, context.previous)
      }
    },

    // 3. Either way: reload from the server so the board shows the truth.
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['issues', workspaceId, projectId] }),
  })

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
    return <p className="text-sm text-slate-500">Loading board…</p>
  }

  const canWrite = atLeast(workspaceData.myRole, 'MEMBER') && !projectData.archived

  const allIssues = issues.data?.content ?? []
  const issuesById = new Map(allIssues.map((issue): [string, Issue] => [issue.id, issue]))
  const byStatus = new Map(issueStatuses.map((status): [IssueStatus, Issue[]] => [status, []]))
  for (const issue of allIssues) {
    byStatus.get(issue.status)?.push(issue)
  }

  function moveIssue(issue: Issue, status: IssueStatus) {
    if (issue.status !== status) {
      move.mutate({ number: issue.number, status })
    }
  }

  return (
    <div>
      <Link to={`/w/${workspaceId}/projects`} className="text-sm text-slate-500 hover:text-slate-700">
        ← {workspaceData.name}
      </Link>

      <div className="mt-2 flex items-center gap-2">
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

      {projectData.archived && (
        <p className="mt-4 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-800">
          This project is archived, so its issues are read-only.
        </p>
      )}

      <ProjectViewTabs workspaceId={workspaceId} projectId={projectId} />

      <BoardFilters
        params={searchParams}
        members={members.data ?? []}
        labels={labels.data ?? []}
        onChange={updateParams}
      />

      {move.isError && (
        <p role="alert" className="mt-4 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">
          Could not move the issue: {getErrorMessage(move.error)} It was put back where it was.
        </p>
      )}

      <div className="mt-6">
        {issues.isPending && <p className="text-sm text-slate-500">Loading issues…</p>}
        <ErrorMessage error={issues.error} />

        {issues.isSuccess && (
          <>
            <DragDropProvider
              onDragEnd={(event) => {
                if (event.canceled) {
                  return
                }
                const { source, target } = event.operation
                if (!source || !target) {
                  return
                }
                const issue = issuesById.get(String(source.id))
                const status = issueStatuses.find((candidate) => candidate === String(target.id))
                if (issue && status) {
                  moveIssue(issue, status)
                }
              }}
            >
              <div className={`flex gap-4 overflow-x-auto pb-4 ${issues.isPlaceholderData ? 'opacity-60' : ''}`}>
                {issueStatuses.map((status) => (
                  <BoardColumn
                    key={status}
                    status={status}
                    issues={byStatus.get(status) ?? []}
                    workspaceId={workspaceId}
                    projectId={projectId}
                    canMove={canWrite}
                    onMove={moveIssue}
                  />
                ))}
              </div>

              <DragOverlay>
                {(source) => {
                  const issue = source ? issuesById.get(String(source.id)) : undefined
                  return issue ? (
                    <div className="w-64 rounded-lg border border-indigo-300 bg-white p-3 shadow-lg">
                      <IssueCardBody issue={issue} />
                    </div>
                  ) : null
                }}
              </DragOverlay>
            </DragDropProvider>

            {issues.data.totalElements > BOARD_LIMIT && (
              <p className="mt-2 text-xs text-slate-500">
                Showing the newest {BOARD_LIMIT} of {issues.data.totalElements} issues. Use the filters to narrow the board down.
              </p>
            )}
          </>
        )}
      </div>
    </div>
  )
}