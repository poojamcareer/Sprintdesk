import { Link } from 'react-router'

export function NotFoundPage() {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-slate-50 px-4 text-center">
      <h1 className="text-2xl font-bold text-slate-900">Page not found</h1>
      <p className="mt-2 text-sm text-slate-600">The page you are looking for does not exist or was moved.</p>
      <Link to="/" className="mt-4 text-sm font-medium text-indigo-600 hover:underline">
        Go to your workspaces
      </Link>
    </div>
  )
}