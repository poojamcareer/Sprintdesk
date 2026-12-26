import { useState } from 'react'
import type { FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router'
import type { Workspace } from '../../api/types'
import {
  deleteWorkspace,
  leaveWorkspace,
  listMembers,
  renameWorkspace,
  transferOwnership,
} from '../../api/workspaces'
import { useAuth } from '../../auth/useAuth'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Field } from '../../components/Field'
import { dangerButtonClass, inputClass, primaryButtonClass, selectClass } from '../../components/styles'
import { atLeast } from '../../lib/roles'
import { useAction } from '../../lib/useAction'
import { useWorkspace } from './useWorkspace'

export function SettingsTab() {
  const { workspaceId = '' } = useParams()
  const workspace = useWorkspace(workspaceId)

  if (!workspace.data) {
    return null
  }
  const current = workspace.data
  const role = current.myRole

  return (
    <div className="space-y-8">
      {atLeast(role, 'ADMIN') && <RenameForm workspace={current} />}
      {role === 'OWNER' && <TransferOwnership workspaceId={workspaceId} />}
      {role !== 'OWNER' && <LeaveSection workspaceId={workspaceId} />}
      {role === 'OWNER' && <DeleteSection workspace={current} />}
    </div>
  )
}

function RenameForm({ workspace }: { workspace: Workspace }) {
  const queryClient = useQueryClient()
  const [name, setName] = useState(workspace.name)

  const rename = useMutation({
    mutationFn: () => renameWorkspace(workspace.id, name.trim()),
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['workspace', workspace.id] }),
        queryClient.invalidateQueries({ queryKey: ['workspaces'] }),
      ])
    },
  })

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    rename.mutate()
  }

  const unchanged = name.trim() === workspace.name || name.trim() === ''

  return (
    <section>
      <h2 className="text-lg font-semibold">Workspace name</h2>
      <form onSubmit={handleSubmit} className="mt-3 flex max-w-lg items-end gap-3">
        <div className="flex-1">
          <Field label="Name" htmlFor="workspace-name">
            <input
              id="workspace-name"
              type="text"
              maxLength={100}
              value={name}
              onChange={(event) => setName(event.target.value)}
              className={inputClass}
            />
          </Field>
        </div>
        <button type="submit" disabled={rename.isPending || unchanged} className={primaryButtonClass}>
          {rename.isPending ? 'Saving…' : 'Save'}
        </button>
      </form>
            {rename.isSuccess && <p role="status" className="mt-2 text-sm text-emerald-600">Saved.</p>}
      <ErrorMessage error={rename.error} />
    </section>
  )
}

function TransferOwnership({ workspaceId }: { workspaceId: string }) {
  const { user } = useAuth()
  const [newOwnerId, setNewOwnerId] = useState('')

  const members = useQuery({
    queryKey: ['members', workspaceId],
    queryFn: () => listMembers(workspaceId),
  })
  const action = useAction([['members', workspaceId], ['workspace', workspaceId], ['workspaces']])

  const candidates = (members.data ?? []).filter((member) => member.userId !== user?.id)
  const chosen = candidates.find((member) => member.userId === newOwnerId)

  function transfer() {
    if (!chosen) {
      return
    }
    if (window.confirm(`Make ${chosen.fullName} the owner? You will become an admin.`)) {
      action.mutate(() => transferOwnership(workspaceId, chosen.userId))
    }
  }

  return (
    <section>
      <h2 className="text-lg font-semibold">Transfer ownership</h2>
      <p className="mt-1 text-sm text-slate-600">
        A workspace has exactly one owner. After the transfer you keep admin rights.
      </p>
      {candidates.length === 0 ? (
        <p className="mt-3 text-sm text-slate-500">Invite someone to the workspace first.</p>
      ) : (
        <div className="mt-3 flex max-w-lg items-center gap-3">
          <select
            aria-label="New owner"
            value={newOwnerId}
            onChange={(event) => setNewOwnerId(event.target.value)}
            className={`${selectClass} flex-1 py-2`}
          >
            <option value="">Choose a member…</option>
            {candidates.map((member) => (
              <option key={member.userId} value={member.userId}>
                {member.fullName} ({member.email}), {member.role}
              </option>
            ))}
          </select>
          <button
            type="button"
            disabled={!chosen || action.isPending}
            onClick={transfer}
            className={dangerButtonClass}
          >
            Transfer
          </button>
        </div>
      )}
      <ErrorMessage error={action.error} />
    </section>
  )
}

function LeaveSection({ workspaceId }: { workspaceId: string }) {
  const navigate = useNavigate()
  const action = useAction([['workspaces']])

  function leave() {
    if (window.confirm('Leave this workspace? You will lose access to its projects and issues.')) {
      action.mutate(() => leaveWorkspace(workspaceId), {
        onSuccess: () => navigate('/', { replace: true }),
      })
    }
  }

  return (
    <section>
      <h2 className="text-lg font-semibold">Leave workspace</h2>
      <p className="mt-1 text-sm text-slate-600">
        You will lose access, and any issues assigned to you become unassigned.
      </p>
      <button type="button" disabled={action.isPending} onClick={leave} className={`${dangerButtonClass} mt-3`}>
        Leave workspace
      </button>
      <ErrorMessage error={action.error} />
    </section>
  )
}

function DeleteSection({ workspace }: { workspace: Workspace }) {
  const navigate = useNavigate()
  const action = useAction([['workspaces']])
  const [confirmName, setConfirmName] = useState('')

  function remove() {
    action.mutate(() => deleteWorkspace(workspace.id), {
      onSuccess: () => navigate('/', { replace: true }),
    })
  }

  return (
    <section className="rounded-lg border border-red-200 bg-red-50 p-4">
      <h2 className="text-lg font-semibold text-red-800">Delete workspace</h2>
      <p className="mt-1 text-sm text-red-700">
        This permanently deletes the workspace with all its projects, issues, comments and labels. It cannot be undone.
      </p>
      <div className="mt-3 max-w-lg">
        <Field label={`Type "${workspace.name}" to confirm`} htmlFor="confirm-name">
          <input
            id="confirm-name"
            type="text"
            value={confirmName}
            onChange={(event) => setConfirmName(event.target.value)}
            className={inputClass}
          />
        </Field>
      </div>
      <button
        type="button"
        disabled={confirmName !== workspace.name || action.isPending}
        onClick={remove}
        className={`${dangerButtonClass} mt-3`}
      >
        {action.isPending ? 'Deleting…' : 'Delete this workspace'}
      </button>
      <ErrorMessage error={action.error} />
    </section>
  )
}