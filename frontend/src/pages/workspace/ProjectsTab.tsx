import { useState } from 'react'
import type { FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useParams } from 'react-router'
import { ApiError, getErrorMessage } from '../../api/client'
import { archiveProject, createProject, deleteProject, listProjects, unarchiveProject } from '../../api/projects'
import type { Project } from '../../api/types'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Field } from '../../components/Field'
import { dangerButtonClass, inputClass, primaryButtonClass, secondaryButtonClass } from '../../components/styles'
import { atLeast } from '../../lib/roles'
import { useAction } from '../../lib/useAction'
import { useMyRole } from './useWorkspace'

export function ProjectsTab() {
  const { workspaceId = '' } = useParams()
  const myRole = useMyRole(workspaceId)
  const canManage = atLeast(myRole, 'ADMIN')
  const [showArchived, setShowArchived] = useState(false)

  const projects = useQuery({
    queryKey: ['projects', workspaceId, showArchived],
    queryFn: () => listProjects(workspaceId, showArchived),
  })
  const action = useAction([['projects', workspaceId]])

  function remove(project: Project) {
    if (window.confirm(`Delete ${project.key} permanently? All of its issues are deleted too.`)) {
      action.mutate(() => deleteProject(workspaceId, project.id))
    }
  }

  return (
    <div>
      <div className="flex items-center justify-between">
        <h2 className="text-lg font-semibold">Projects</h2>
        <label className="flex items-center gap-2 text-sm text-slate-600">
          <input
            type="checkbox"
            checked={showArchived}
            onChange={(event) => setShowArchived(event.target.checked)}
          />
          Show archived
        </label>
      </div>

      {canManage && <CreateProjectForm workspaceId={workspaceId} />}

      <div className="mt-6">
        {projects.isPending && <p className="text-sm text-slate-500">Loading projects…</p>}
        <ErrorMessage error={projects.error} />

        {projects.isSuccess && projects.data.length === 0 && (
          <div className="rounded-lg border border-dashed border-slate-300 bg-white p-8 text-center">
            <p className="font-medium">{showArchived ? 'No archived projects' : 'No projects yet'}</p>
            {!showArchived && (
              <p className="mt-1 text-sm text-slate-600">
                {canManage
                  ? 'Create your first project above.'
                  : 'Ask a workspace admin to create one.'}
              </p>
            )}
          </div>
        )}

        {projects.isSuccess && projects.data.length > 0 && (
          <ul className="space-y-3">
            {projects.data.map((project) => (
              <li
                key={project.id}
                className="flex items-start justify-between gap-4 rounded-lg border border-slate-200 bg-white p-4 shadow-sm"
              >
                <div className="min-w-0">
                  <div className="flex items-center gap-2">
                    <span className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs font-semibold text-slate-700">
                      {project.key}
                    </span>
                                        <h3 className="truncate font-semibold">
                      <Link
                        to={`/w/${workspaceId}/projects/${project.id}`}
                        className="hover:text-indigo-600 hover:underline"
                      >
                        {project.name}
                      </Link>
                    </h3>
                    {project.archived && (
                      <span className="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-medium text-amber-700">
                        Archived
                      </span>
                    )}
                  </div>
                  {project.description && (
                    <p className="mt-1 text-sm text-slate-600">{project.description}</p>
                  )}
                </div>

                {canManage && (
                  <div className="flex shrink-0 gap-2">
                    {project.archived ? (
                      <>
                        <button
                          type="button"
                          disabled={action.isPending}
                          onClick={() => action.mutate(() => unarchiveProject(workspaceId, project.id))}
                          className={secondaryButtonClass}
                        >
                          Unarchive
                        </button>
                        <button
                          type="button"
                          disabled={action.isPending}
                          onClick={() => remove(project)}
                          className={dangerButtonClass}
                        >
                          Delete
                        </button>
                      </>
                    ) : (
                      <button
                        type="button"
                        disabled={action.isPending}
                        onClick={() => action.mutate(() => archiveProject(workspaceId, project.id))}
                        className={secondaryButtonClass}
                      >
                        Archive
                      </button>
                    )}
                  </div>
                )}
              </li>
            ))}
          </ul>
        )}
        <ErrorMessage error={action.error} />
      </div>
    </div>
  )
}

function CreateProjectForm({ workspaceId }: { workspaceId: string }) {
  const queryClient = useQueryClient()
  const [key, setKey] = useState('')
  const [name, setName] = useState('')
  const [description, setDescription] = useState('')

  const create = useMutation({
    mutationFn: () =>
      createProject(workspaceId, {
        key,
        name: name.trim(),
        description: description.trim() || undefined,
      }),
    onSuccess: async () => {
      setKey('')
      setName('')
      setDescription('')
      await queryClient.invalidateQueries({ queryKey: ['projects', workspaceId] })
    },
  })

  const fieldErrors: Record<string, string> =
    create.error instanceof ApiError ? create.error.fieldErrors : {}
  const generalError =
    create.isError && Object.keys(fieldErrors).length === 0 ? getErrorMessage(create.error) : null

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    create.mutate()
  }

  return (
    <form onSubmit={handleSubmit} className="mt-4 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <div className="grid gap-3 sm:grid-cols-[8rem_1fr]">
        <Field label="Key" htmlFor="project-key" error={fieldErrors.key}>
          <input
            id="project-key"
            type="text"
            required
            maxLength={10}
            pattern="[A-Za-z][A-Za-z0-9]{1,9}"
            title="2 to 10 letters or digits, starting with a letter"
            placeholder="WEB"
            value={key}
            onChange={(event) => setKey(event.target.value.toUpperCase())}
            className={`${inputClass} font-mono`}
          />
        </Field>
        <Field label="Name" htmlFor="project-name" error={fieldErrors.name}>
          <input
            id="project-name"
            type="text"
            required
            maxLength={100}
            placeholder="Website redesign"
            value={name}
            onChange={(event) => setName(event.target.value)}
            className={inputClass}
          />
        </Field>
      </div>
      <div className="mt-3">
        <Field label="Description (optional)" htmlFor="project-description" error={fieldErrors.description}>
          <input
            id="project-description"
            type="text"
            maxLength={2000}
            value={description}
            onChange={(event) => setDescription(event.target.value)}
            className={inputClass}
          />
        </Field>
      </div>
      <div className="mt-4 flex items-center gap-3">
        <button type="submit" disabled={create.isPending} className={primaryButtonClass}>
          {create.isPending ? 'Creating…' : 'Create project'}
        </button>
        <p className="text-xs text-slate-500">The key becomes the prefix of every issue, like WEB-12. It cannot be changed later.</p>
      </div>
      {generalError && (
        <p role="alert" className="mt-2 text-sm text-red-600">
          {generalError}
        </p>
      )}
    </form>
  )
}