import { useState } from 'react'
import type { FormEvent } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useParams } from 'react-router'
import { ApiError, getErrorMessage } from '../../api/client'
import { createLabel, deleteLabel, updateLabel } from '../../api/labels'
import type { Label } from '../../api/types'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Field } from '../../components/Field'
import { LabelChip } from '../../components/IssueBadges'
import {
  dangerButtonClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '../../components/styles'
import { useLabels } from '../../lib/queries'
import { atLeast } from '../../lib/roles'
import { useAction } from '../../lib/useAction'
import { useMyRole } from './useWorkspace'

const defaultColor = '#6366f1'
const colorInputClass = 'h-9 w-12 cursor-pointer rounded-md border border-slate-300 bg-white p-1'

export function LabelsTab() {
  const { workspaceId = '' } = useParams()
  const myRole = useMyRole(workspaceId)
  const canManage = atLeast(myRole, 'ADMIN')
  const labels = useLabels(workspaceId)

  return (
    <div>
      <h2 className="text-lg font-semibold">Labels</h2>
      <p className="mt-1 text-sm text-slate-600">
        Labels are shared by every project in this workspace. Names are unique, ignoring capital letters.
      </p>

      {canManage && <CreateLabelForm workspaceId={workspaceId} />}

      <div className="mt-6">
        {labels.isPending && <p className="text-sm text-slate-500">Loading labels…</p>}
        <ErrorMessage error={labels.error} />

        {labels.isSuccess && labels.data.length === 0 && (
          <div className="rounded-lg border border-dashed border-slate-300 bg-white p-8 text-center">
            <p className="font-medium">No labels yet</p>
            <p className="mt-1 text-sm text-slate-600">
              {canManage ? 'Create your first label above.' : 'Ask a workspace admin to create some.'}
            </p>
          </div>
        )}

        {labels.isSuccess && labels.data.length > 0 && (
          <ul className="divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white shadow-sm">
            {labels.data.map((label) => (
              <LabelRow key={label.id} label={label} workspaceId={workspaceId} canManage={canManage} />
            ))}
          </ul>
        )}
      </div>
    </div>
  )
}

function CreateLabelForm({ workspaceId }: { workspaceId: string }) {
  const queryClient = useQueryClient()
  const [name, setName] = useState('')
  const [color, setColor] = useState(defaultColor)

  const create = useMutation({
    mutationFn: () => createLabel(workspaceId, name.trim(), color),
    onSuccess: async () => {
      setName('')
      await queryClient.invalidateQueries({ queryKey: ['labels', workspaceId] })
    },
  })

  const fieldErrors: Record<string, string> = create.error instanceof ApiError ? create.error.fieldErrors : {}
  const generalError =
    create.isError && Object.keys(fieldErrors).length === 0 ? getErrorMessage(create.error) : null

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    create.mutate()
  }

  return (
    <form onSubmit={handleSubmit} className="mt-4 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <div className="flex flex-wrap items-end gap-3">
        <div className="min-w-48 flex-1">
          <Field label="Name" htmlFor="label-name" error={fieldErrors.name}>
            <input
              id="label-name"
              type="text"
              required
              maxLength={50}
              placeholder="bug"
              value={name}
              onChange={(event) => setName(event.target.value)}
              className={inputClass}
            />
          </Field>
        </div>
        <div>
          <Field label="Color" htmlFor="label-color" error={fieldErrors.color}>
            <input
              id="label-color"
              type="color"
              value={color}
              onChange={(event) => setColor(event.target.value)}
              className={colorInputClass}
            />
          </Field>
        </div>
        <div className="pb-2">
          <LabelChip label={{ id: 'preview', name: name.trim() || 'Preview', color }} />
        </div>
        <button type="submit" disabled={create.isPending || !name.trim()} className={primaryButtonClass}>
          {create.isPending ? 'Creating…' : 'Create label'}
        </button>
      </div>
      {generalError && (
        <p role="alert" className="mt-2 text-sm text-red-600">
          {generalError}
        </p>
      )}
    </form>
  )
}

interface LabelRowProps {
  label: Label
  workspaceId: string
  canManage: boolean
}

function LabelRow({ label, workspaceId, canManage }: LabelRowProps) {
  const [editing, setEditing] = useState(false)
  const [name, setName] = useState(label.name)
  const [color, setColor] = useState(label.color)

  // Issues show their labels, so changing or deleting one refreshes the issue lists too.
  const action = useAction([['labels', workspaceId], ['issues', workspaceId], ['issue', workspaceId]])

  function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    action.mutate(() => updateLabel(workspaceId, label.id, name.trim(), color), {
      onSuccess: () => setEditing(false),
    })
  }

  function cancel() {
    setName(label.name)
    setColor(label.color)
    setEditing(false)
  }

  function remove() {
    if (window.confirm(`Delete the label "${label.name}"? It is removed from every issue.`)) {
      action.mutate(() => deleteLabel(workspaceId, label.id))
    }
  }

  return (
    <li className="px-4 py-3">
      {editing ? (
        <form onSubmit={save} className="flex flex-wrap items-center gap-3">
          <input
            type="text"
            required
            maxLength={50}
            aria-label="Label name"
            value={name}
            onChange={(event) => setName(event.target.value)}
            className={`${inputClass} max-w-xs`}
          />
          <input
            type="color"
            aria-label="Label color"
            value={color}
            onChange={(event) => setColor(event.target.value)}
            className={colorInputClass}
          />
          <LabelChip label={{ id: label.id, name: name.trim() || 'Preview', color }} />
          <button type="submit" disabled={action.isPending || !name.trim()} className={primaryButtonClass}>
            {action.isPending ? 'Saving…' : 'Save'}
          </button>
          <button type="button" onClick={cancel} className={secondaryButtonClass}>
            Cancel
          </button>
        </form>
      ) : (
        <div className="flex items-center justify-between gap-3">
          <LabelChip label={label} />
          {canManage && (
            <div className="flex gap-2">
              <button type="button" onClick={() => setEditing(true)} className={secondaryButtonClass}>
                Edit
              </button>
              <button type="button" disabled={action.isPending} onClick={remove} className={dangerButtonClass}>
                Delete
              </button>
            </div>
          )}
        </div>
      )}
      <ErrorMessage error={action.error} />
    </li>
  )
}