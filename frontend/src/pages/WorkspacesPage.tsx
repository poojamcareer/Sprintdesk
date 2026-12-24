import { useState } from 'react'
import type { FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router'
import { ErrorMessage } from '../components/ErrorMessage'
import { RoleBadge } from '../components/RoleBadge'
import { inputClass, primaryButtonClass } from '../components/styles'
import { createWorkspace, listWorkspaces } from '../api/workspaces'

export function WorkspacesPage() {
  const queryClient = useQueryClient()
  const [name, setName] = useState('')

  const workspaces = useQuery({ queryKey: ['workspaces'], queryFn: listWorkspaces })

  const create = useMutation({
    mutationFn: createWorkspace,
    onSuccess: async () => {
      setName('')
      await queryClient.invalidateQueries({ queryKey: ['workspaces'] })
    },
  })

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const trimmed = name.trim()
    if (trimmed) {
      create.mutate(trimmed)
    }
  }

  return (
    <div>
      <h1 className="text-2xl font-bold">Your workspaces</h1>
      <p className="mt-1 text-sm text-slate-600">
        A workspace is a team or company. Its projects and issues live inside it.{' '}
        <Link to="/accept-invite" className="font-medium text-indigo-600 hover:underline">
          Have an invitation code?
        </Link>
      </p>

      <form onSubmit={handleSubmit} className="mt-6 flex gap-2">
        <input
          type="text"
          placeholder="New workspace name"
          aria-label="New workspace name"
          maxLength={100}
          value={name}
          onChange={(event) => setName(event.target.value)}
          className={inputClass}
        />
        <button
          type="submit"
          disabled={create.isPending || !name.trim()}
          className={`${primaryButtonClass} shrink-0`}
        >
          {create.isPending ? 'Creating…' : 'Create workspace'}
        </button>
      </form>
      <ErrorMessage error={create.error} />

      <div className="mt-8">
        {workspaces.isPending && <p className="text-sm text-slate-500">Loading workspaces…</p>}
        <ErrorMessage error={workspaces.error} />

        {workspaces.isSuccess && workspaces.data.length === 0 && (
          <div className="rounded-lg border border-dashed border-slate-300 bg-white p-8 text-center">
            <p className="font-medium">No workspaces yet</p>
            <p className="mt-1 text-sm text-slate-600">Create your first workspace above to get started.</p>
          </div>
        )}

        {workspaces.isSuccess && workspaces.data.length > 0 && (
          <ul className="grid gap-4 sm:grid-cols-2">
            {workspaces.data.map((workspace) => (
              <li key={workspace.id}>
                <Link
                  to={`/w/${workspace.id}`}
                  className="block rounded-lg border border-slate-200 bg-white p-4 shadow-sm transition hover:border-indigo-300 hover:shadow"
                >
                  <div className="flex items-start justify-between gap-2">
                    <h2 className="font-semibold">{workspace.name}</h2>
                    <RoleBadge role={workspace.myRole} />
                  </div>
                  <p className="mt-2 text-xs text-slate-500">
                    Created {new Date(workspace.createdAt).toLocaleDateString()}
                  </p>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  )
}