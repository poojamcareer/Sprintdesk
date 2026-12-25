import { useState } from 'react'
import type { FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { addComment, deleteComment, editComment, listComments } from '../../api/comments'
import type { IssueComment } from '../../api/types'
import { Avatar } from '../../components/Avatar'
import { ErrorMessage } from '../../components/ErrorMessage'
import { dangerButtonClass, inputClass, primaryButtonClass, secondaryButtonClass } from '../../components/styles'
import { formatDateTime } from '../../lib/format'
import { useAction } from '../../lib/useAction'

interface CommentsSectionProps {
  workspaceId: string
  projectId: string
  number: string
  canWrite: boolean
  isAdmin: boolean
  currentUserId: string | undefined
}

export function CommentsSection({
  workspaceId,
  projectId,
  number,
  canWrite,
  isAdmin,
  currentUserId,
}: CommentsSectionProps) {
  const queryClient = useQueryClient()
  const [body, setBody] = useState('')

  const comments = useQuery({
    queryKey: ['comments', workspaceId, projectId, number],
    queryFn: () => listComments(workspaceId, projectId, number),
  })

  const add = useMutation({
    mutationFn: () => addComment(workspaceId, projectId, number, body.trim()),
    onSuccess: async () => {
      setBody('')
      await queryClient.invalidateQueries({ queryKey: ['comments', workspaceId, projectId, number] })
    },
  })

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (body.trim()) {
      add.mutate()
    }
  }

  return (
    <section className="mt-10">
      <h2 className="text-lg font-semibold">
        Comments{comments.isSuccess ? ` (${comments.data.totalElements})` : ''}
      </h2>

      {comments.isPending && <p className="mt-3 text-sm text-slate-500">Loading comments…</p>}
      <ErrorMessage error={comments.error} />

      {comments.isSuccess && comments.data.content.length === 0 && (
        <p className="mt-3 text-sm text-slate-500">No comments yet.</p>
      )}

      {comments.isSuccess && comments.data.content.length > 0 && (
        <ul className="mt-3 space-y-3">
          {comments.data.content.map((comment) => {
            const own = comment.author.id === currentUserId
            return (
              <CommentItem
                key={comment.id}
                comment={comment}
                workspaceId={workspaceId}
                projectId={projectId}
                number={number}
                canEdit={canWrite && own}
                canDelete={canWrite && (own || isAdmin)}
              />
            )
          })}
        </ul>
      )}
      {comments.isSuccess && comments.data.totalElements > comments.data.content.length && (
        <p className="mt-2 text-xs text-slate-500">
          Showing the first {comments.data.content.length} of {comments.data.totalElements} comments.
        </p>
      )}

      {canWrite && (
        <form onSubmit={handleSubmit} className="mt-4">
          <textarea
            rows={3}
            maxLength={5000}
            placeholder="Write a comment"
            aria-label="New comment"
            value={body}
            onChange={(event) => setBody(event.target.value)}
            className={inputClass}
          />
          <button type="submit" disabled={add.isPending || !body.trim()} className={`${primaryButtonClass} mt-2`}>
            {add.isPending ? 'Posting…' : 'Comment'}
          </button>
          <ErrorMessage error={add.error} />
        </form>
      )}
    </section>
  )
}

interface CommentItemProps {
  comment: IssueComment
  workspaceId: string
  projectId: string
  number: string
  canEdit: boolean
  canDelete: boolean
}

function CommentItem({ comment, workspaceId, projectId, number, canEdit, canDelete }: CommentItemProps) {
  const [editing, setEditing] = useState(false)
  const [body, setBody] = useState(comment.body)
  const action = useAction([['comments', workspaceId, projectId, number]])

  function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    action.mutate(() => editComment(workspaceId, projectId, number, comment.id, body.trim()), {
      onSuccess: () => setEditing(false),
    })
  }

  function cancel() {
    setBody(comment.body)
    setEditing(false)
  }

  function remove() {
    if (window.confirm('Delete this comment?')) {
      action.mutate(() => deleteComment(workspaceId, projectId, number, comment.id))
    }
  }

  return (
    <li className="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <div className="flex items-center justify-between gap-2">
        <div className="flex min-w-0 items-center gap-2">
          <Avatar name={comment.author.fullName} size="md" />
          <div className="min-w-0">
            <p className="truncate text-sm font-medium">{comment.author.fullName}</p>
            <p className="text-xs text-slate-500">
              {formatDateTime(comment.createdAt)}
              {comment.edited && ' (edited)'}
            </p>
          </div>
        </div>
        {!editing && (canEdit || canDelete) && (
          <div className="flex gap-2">
            {canEdit && (
              <button type="button" onClick={() => setEditing(true)} className={secondaryButtonClass}>
                Edit
              </button>
            )}
            {canDelete && (
              <button type="button" disabled={action.isPending} onClick={remove} className={dangerButtonClass}>
                Delete
              </button>
            )}
          </div>
        )}
      </div>

      {editing ? (
        <form onSubmit={save} className="mt-3">
          <textarea
            rows={3}
            maxLength={5000}
            aria-label="Edit comment"
            value={body}
            onChange={(event) => setBody(event.target.value)}
            className={inputClass}
          />
          <div className="mt-2 flex gap-2">
            <button type="submit" disabled={action.isPending || !body.trim()} className={primaryButtonClass}>
              {action.isPending ? 'Saving…' : 'Save'}
            </button>
            <button type="button" onClick={cancel} className={secondaryButtonClass}>
              Cancel
            </button>
          </div>
        </form>
      ) : (
        <p className="mt-3 whitespace-pre-wrap break-words text-sm text-slate-800">{comment.body}</p>
      )}
      <ErrorMessage error={action.error} />
    </li>
  )
}