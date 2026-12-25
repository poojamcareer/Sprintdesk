import { useState } from 'react'
import type { FormEvent } from 'react'
import { ApiError } from '../../api/client'
import { updateIssue } from '../../api/issues'
import type { Issue, IssuePriority, IssueType } from '../../api/types'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Field } from '../../components/Field'
import { inputClass, primaryButtonClass, secondaryButtonClass, selectClass } from '../../components/styles'
import { issuePriorities, issueTypes, priorityLabel, typeLabel } from '../../lib/issueMeta'
import { useAction } from '../../lib/useAction'

interface IssueEditFormProps {
  issue: Issue
  workspaceId: string
  projectId: string
  onDone: () => void
}

const selectFieldClass = `${selectClass} w-full py-2`

export function IssueEditForm({ issue, workspaceId, projectId, onDone }: IssueEditFormProps) {
  const [title, setTitle] = useState(issue.title)
  const [description, setDescription] = useState(issue.description ?? '')
  const [type, setType] = useState<IssueType>(issue.type)
  const [priority, setPriority] = useState<IssuePriority>(issue.priority)
  const [dueDate, setDueDate] = useState(issue.dueDate ?? '')

  const action = useAction([
    ['issue', workspaceId, projectId, String(issue.number)],
    ['issues', workspaceId, projectId],
  ])

  const fieldErrors: Record<string, string> = action.error instanceof ApiError ? action.error.fieldErrors : {}
  const hasFieldErrors = Object.keys(fieldErrors).length > 0

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    action.mutate(
      () =>
        updateIssue(workspaceId, projectId, issue.number, {
          title: title.trim(),
          description: description.trim() || null,
          type,
          priority,
          dueDate: dueDate || null,
        }),
      { onSuccess: onDone },
    )
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-3">
      <Field label="Title" htmlFor="edit-title" error={fieldErrors.title}>
        <input
          id="edit-title"
          type="text"
          required
          maxLength={200}
          value={title}
          onChange={(event) => setTitle(event.target.value)}
          className={inputClass}
        />
      </Field>
      <Field label="Description" htmlFor="edit-description" error={fieldErrors.description}>
        <textarea
          id="edit-description"
          rows={6}
          maxLength={10000}
          value={description}
          onChange={(event) => setDescription(event.target.value)}
          className={inputClass}
        />
      </Field>
      <div className="grid gap-3 sm:grid-cols-3">
        <Field label="Type" htmlFor="edit-type">
          <select
            id="edit-type"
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
        <Field label="Priority" htmlFor="edit-priority">
          <select
            id="edit-priority"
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
        <Field label="Due date" htmlFor="edit-due" error={fieldErrors.dueDate}>
          <input
            id="edit-due"
            type="date"
            value={dueDate}
            onChange={(event) => setDueDate(event.target.value)}
            className={inputClass}
          />
        </Field>
      </div>
      <div className="flex gap-3">
        <button type="submit" disabled={action.isPending || !title.trim()} className={primaryButtonClass}>
          {action.isPending ? 'Saving…' : 'Save changes'}
        </button>
        <button type="button" onClick={onDone} className={secondaryButtonClass}>
          Cancel
        </button>
      </div>
      {!hasFieldErrors && <ErrorMessage error={action.error} />}
    </form>
  )
}