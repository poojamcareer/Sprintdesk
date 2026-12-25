import { useState } from 'react'
import type { FormEvent } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { ApiError, getErrorMessage } from '../../api/client'
import { createIssue } from '../../api/issues'
import type { IssuePriority, IssueStatus, IssueType, Member } from '../../api/types'
import { Field } from '../../components/Field'
import { inputClass, primaryButtonClass, secondaryButtonClass, selectClass } from '../../components/styles'
import {
  issuePriorities,
  issueStatuses,
  issueTypes,
  priorityLabel,
  statusLabel,
  typeLabel,
} from '../../lib/issueMeta'

interface CreateIssueFormProps {
  workspaceId: string
  projectId: string
  members: Member[]
  onCancel: () => void
}

const selectFieldClass = `${selectClass} w-full py-2`

export function CreateIssueForm({ workspaceId, projectId, members, onCancel }: CreateIssueFormProps) {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [type, setType] = useState<IssueType>('TASK')
  const [priority, setPriority] = useState<IssuePriority>('MEDIUM')
  const [status, setStatus] = useState<IssueStatus>('BACKLOG')
  const [assigneeId, setAssigneeId] = useState('')
  const [dueDate, setDueDate] = useState('')

  const create = useMutation({
    mutationFn: () =>
      createIssue(workspaceId, projectId, {
        title: title.trim(),
        description: description.trim() || undefined,
        type,
        priority,
        status,
        assigneeId: assigneeId || undefined,
        dueDate: dueDate || undefined,
      }),
    onSuccess: async (issue) => {
      await queryClient.invalidateQueries({ queryKey: ['issues', workspaceId, projectId] })
      navigate(`/w/${workspaceId}/projects/${projectId}/issues/${issue.number}`)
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
      <h2 className="mb-3 text-lg font-semibold">New issue</h2>
      <div className="space-y-3">
        <Field label="Title" htmlFor="issue-title" error={fieldErrors.title}>
          <input
            id="issue-title"
            type="text"
            required
            maxLength={200}
            value={title}
            onChange={(event) => setTitle(event.target.value)}
            className={inputClass}
          />
        </Field>
        <Field label="Description (optional)" htmlFor="issue-description" error={fieldErrors.description}>
          <textarea
            id="issue-description"
            rows={4}
            maxLength={10000}
            value={description}
            onChange={(event) => setDescription(event.target.value)}
            className={inputClass}
          />
        </Field>

        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          <Field label="Type" htmlFor="issue-type">
            <select
              id="issue-type"
              value={type}
              onChange={(event) => setType(event.target.value as IssueType)}
              className={selectFieldClass}
            >
              {issueTypes.map((option) => (
                <option key={option} value={option}>
                  {typeLabel[option]}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Priority" htmlFor="issue-priority">
            <select
              id="issue-priority"
              value={priority}
              onChange={(event) => setPriority(event.target.value as IssuePriority)}
              className={selectFieldClass}
            >
              {issuePriorities.map((option) => (
                <option key={option} value={option}>
                  {priorityLabel[option]}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Status" htmlFor="issue-status">
            <select
              id="issue-status"
              value={status}
              onChange={(event) => setStatus(event.target.value as IssueStatus)}
              className={selectFieldClass}
            >
              {issueStatuses.map((option) => (
                <option key={option} value={option}>
                  {statusLabel[option]}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Assignee" htmlFor="issue-assignee">
            <select
              id="issue-assignee"
              value={assigneeId}
              onChange={(event) => setAssigneeId(event.target.value)}
              className={selectFieldClass}
            >
              <option value="">Unassigned</option>
              {members.map((member) => (
                <option key={member.userId} value={member.userId}>
                  {member.fullName}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Due date (optional)" htmlFor="issue-due" error={fieldErrors.dueDate}>
            <input
              id="issue-due"
              type="date"
              value={dueDate}
              onChange={(event) => setDueDate(event.target.value)}
              className={inputClass}
            />
          </Field>
        </div>
      </div>

      <div className="mt-4 flex items-center gap-3">
        <button type="submit" disabled={create.isPending || !title.trim()} className={primaryButtonClass}>
          {create.isPending ? 'Creating…' : 'Create issue'}
        </button>
        <button type="button" onClick={onCancel} className={secondaryButtonClass}>
          Cancel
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