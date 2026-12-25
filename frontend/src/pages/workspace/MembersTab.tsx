import { useState } from 'react'
import type { FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useParams } from 'react-router'
import { createInvitation, listInvitations, revokeInvitation } from '../../api/invitations.ts'
import type { Invitation, Member, WorkspaceRole } from '../../api/types'
import { changeMemberRole, listMembers, removeMember } from '../../api/workspaces'
import { useAuth } from '../../auth/useAuth'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Field } from '../../components/Field'
import { RoleBadge } from '../../components/RoleBadge'
import {
  dangerButtonClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
  selectClass,
} from '../../components/styles'
import { atLeast, grantableRoles, outranks } from '../../lib/roles'
import { useAction } from '../../lib/useAction'
import { useMyRole } from './useWorkspace'

export function MembersTab() {
  const { workspaceId = '' } = useParams()
  const myRole = useMyRole(workspaceId)
  const { user } = useAuth()
  const canManage = atLeast(myRole, 'ADMIN')
  const assignable = grantableRoles(myRole)

  const members = useQuery({
    queryKey: ['members', workspaceId],
    queryFn: () => listMembers(workspaceId),
  })
  const action = useAction([['members', workspaceId]])

  function remove(member: Member) {
    if (window.confirm(`Remove ${member.fullName} from this workspace?`)) {
      action.mutate(() => removeMember(workspaceId, member.userId))
    }
  }

  return (
    <div className="space-y-10">
      <section>
        <h2 className="text-lg font-semibold">Members</h2>

        {members.isPending && <p className="mt-3 text-sm text-slate-500">Loading members…</p>}
        <ErrorMessage error={members.error} />

        {members.isSuccess && (
          <ul className="mt-3 divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white shadow-sm">
            {members.data.map((member) => {
              const isMe = member.userId === user?.id
              const manageable = canManage && !isMe && outranks(myRole, member.role)

              return (
                <li key={member.userId} className="flex flex-wrap items-center justify-between gap-3 px-4 py-3">
                  <div className="min-w-0">
                    <p className="truncate font-medium">
                      {member.fullName}
                      {isMe && <span className="ml-2 text-xs font-normal text-slate-500">(you)</span>}
                    </p>
                    <p className="truncate text-sm text-slate-600">{member.email}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    {manageable ? (
                      <select
                        aria-label={`Role of ${member.fullName}`}
                        value={member.role}
                        disabled={action.isPending}
                         onChange={(event) => {
                          // Read the value now: a controlled <select> snaps back to its old value
                          // as soon as this handler returns, before the request is built.
                          const newRole = event.target.value as WorkspaceRole
                          action.mutate(() => changeMemberRole(workspaceId, member.userId, newRole))
                        }}
                        className={selectClass}
                      >
                        {assignable.map((role) => (
                          <option key={role} value={role}>
                            {role}
                          </option>
                        ))}
                      </select>
                    ) : (
                      <RoleBadge role={member.role} />
                    )}
                    {manageable && (
                      <button
                        type="button"
                        disabled={action.isPending}
                        onClick={() => remove(member)}
                        className={dangerButtonClass}
                      >
                        Remove
                      </button>
                    )}
                  </div>
                </li>
              )
            })}
          </ul>
        )}
        <ErrorMessage error={action.error} />
      </section>

      {canManage && (
        <section>
          <h2 className="text-lg font-semibold">Invite people</h2>
          <InviteForm workspaceId={workspaceId} myRole={myRole} />
          <PendingInvitations workspaceId={workspaceId} myRole={myRole} />
        </section>
      )}
    </div>
  )
}

function InviteForm({ workspaceId, myRole }: { workspaceId: string; myRole: WorkspaceRole }) {
  const queryClient = useQueryClient()
  const roles = grantableRoles(myRole)
  const [email, setEmail] = useState('')
  const [role, setRole] = useState<WorkspaceRole>('MEMBER')
  const [link, setLink] = useState<string | null>(null)
  const [copied, setCopied] = useState(false)

  const invite = useMutation({
    mutationFn: () => createInvitation(workspaceId, email.trim(), role),
    onSuccess: async (created) => {
      setEmail('')
      setCopied(false)
      setLink(`${window.location.origin}/accept-invite?token=${encodeURIComponent(created.inviteToken)}`)
      await queryClient.invalidateQueries({ queryKey: ['invitations', workspaceId] })
    },
  })

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    invite.mutate()
  }

  async function copyLink() {
    if (!link) {
      return
    }
    try {
      await navigator.clipboard.writeText(link)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  return (
    <div className="mt-3 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <form onSubmit={handleSubmit} className="flex flex-wrap items-end gap-3">
        <div className="min-w-56 flex-1">
          <Field label="Email address" htmlFor="invite-email">
            <input
              id="invite-email"
              type="email"
              required
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              className={inputClass}
            />
          </Field>
        </div>
        <div>
          <Field label="Role" htmlFor="invite-role">
            <select
              id="invite-role"
              value={role}
              onChange={(event) => setRole(event.target.value as WorkspaceRole)}
              className={`${selectClass} py-2`}
            >
              {roles.map((option) => (
                <option key={option} value={option}>
                  {option}
                </option>
              ))}
            </select>
          </Field>
        </div>
        <button type="submit" disabled={invite.isPending} className={primaryButtonClass}>
          {invite.isPending ? 'Creating…' : 'Create invitation'}
        </button>
      </form>
      <ErrorMessage error={invite.error} />

      {link && (
        <div className="mt-4 rounded-md border border-amber-200 bg-amber-50 p-3 text-sm">
          <p className="font-medium text-amber-900">Invitation created. Send this link to your teammate.</p>
          <p className="mt-1 text-amber-800">
            Email delivery arrives in a later phase, so for now you share the link yourself. It is shown only
            once, and it works only for the invited email address.
          </p>
          <div className="mt-2 flex gap-2">
            <input
              readOnly
              value={link}
              aria-label="Invitation link"
              onFocus={(event) => event.currentTarget.select()}
              className={inputClass}
            />
            <button type="button" onClick={() => void copyLink()} className={secondaryButtonClass}>
              {copied ? 'Copied' : 'Copy'}
            </button>
          </div>
        </div>
      )}
    </div>
  )
}

function PendingInvitations({ workspaceId, myRole }: { workspaceId: string; myRole: WorkspaceRole }) {
  const invitations = useQuery({
    queryKey: ['invitations', workspaceId],
    queryFn: () => listInvitations(workspaceId),
  })
  const action = useAction([['invitations', workspaceId]])

  function revoke(invitation: Invitation) {
    if (window.confirm(`Revoke the invitation for ${invitation.email}?`)) {
      action.mutate(() => revokeInvitation(workspaceId, invitation.id))
    }
  }

  return (
    <div className="mt-6">
      <h3 className="text-sm font-semibold text-slate-700">Pending invitations</h3>
      {invitations.isPending && <p className="mt-2 text-sm text-slate-500">Loading…</p>}
      <ErrorMessage error={invitations.error} />

      {invitations.isSuccess && invitations.data.length === 0 && (
        <p className="mt-2 text-sm text-slate-500">No pending invitations.</p>
      )}

      {invitations.isSuccess && invitations.data.length > 0 && (
        <ul className="mt-2 divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white shadow-sm">
          {invitations.data.map((invitation) => {
            const expired = new Date(invitation.expiresAt).getTime() < Date.now()
            return (
              <li key={invitation.id} className="flex flex-wrap items-center justify-between gap-3 px-4 py-3">
                <div className="min-w-0">
                  <p className="truncate font-medium">{invitation.email}</p>
                  <p className="text-xs text-slate-500">
                    {expired ? 'Expired' : 'Expires'} {new Date(invitation.expiresAt).toLocaleDateString()}
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <RoleBadge role={invitation.role} />
                  {outranks(myRole, invitation.role) && (
                    <button
                      type="button"
                      disabled={action.isPending}
                      onClick={() => revoke(invitation)}
                      className={dangerButtonClass}
                    >
                      Revoke
                    </button>
                  )}
                </div>
              </li>
            )
          })}
        </ul>
      )}
      <ErrorMessage error={action.error} />
    </div>
  )
}