import { useState } from 'react'
import type { FormEvent } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router'
import { acceptInvitation } from '../api/invitations.ts'
import { useAuth } from '../auth/useAuth'
import { AuthCard } from '../components/AuthCard'
import { ErrorMessage } from '../components/ErrorMessage'
import { Field } from '../components/Field'
import { FullPageMessage } from '../components/FullPageMessage'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '../components/styles'

export function AcceptInvitePage() {
  const { status, user } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [searchParams] = useSearchParams()
  const [token, setToken] = useState(searchParams.get('token') ?? '')

  const accept = useMutation({
    mutationFn: () => acceptInvitation(token.trim()),
    onSuccess: async (workspace) => {
      await queryClient.invalidateQueries({ queryKey: ['workspaces'] })
      navigate(`/w/${workspace.id}`, { replace: true })
    },
  })

  if (status === 'loading') {
    return <FullPageMessage text="Loading…" />
  }

  if (status === 'anonymous') {
    // Both links remember this page, so the visitor returns here after logging in or registering.
    const returnTo = { from: `${location.pathname}${location.search}` }
    return (
      <AuthCard title="You have been invited to a workspace" footer={null}>
        <p className="mb-4 text-sm text-slate-600">
          Log in, or create an account with the email address this invitation was sent to. You will
          come back here to accept it.
        </p>
        <div className="flex gap-2">
          <Link to="/login" state={returnTo} className={`${primaryButtonClass} flex-1`}>
            Log in
          </Link>
          <Link to="/register" state={returnTo} className={`${secondaryButtonClass} flex-1`}>
            Create account
          </Link>
        </div>
      </AuthCard>
    )
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    accept.mutate()
  }

  return (
    <AuthCard
      title="Accept a workspace invitation"
      footer={
        <Link to="/" className="font-medium text-indigo-600 hover:underline">
          Back to your workspaces
        </Link>
      }
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <p className="text-sm text-slate-600">
          You are logged in as <strong>{user?.email}</strong>. An invitation only works for the email
          address it was sent to.
        </p>
        <Field label="Invitation code" htmlFor="token">
          <input
            id="token"
            type="text"
            required
            value={token}
            onChange={(event) => setToken(event.target.value)}
            className={inputClass}
          />
        </Field>
        <ErrorMessage error={accept.error} />
        <button
          type="submit"
          disabled={accept.isPending || !token.trim()}
          className={`${primaryButtonClass} w-full`}
        >
          {accept.isPending ? 'Accepting…' : 'Accept invitation'}
        </button>
      </form>
    </AuthCard>
  )
}