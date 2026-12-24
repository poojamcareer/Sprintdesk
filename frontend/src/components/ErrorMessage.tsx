import { getErrorMessage } from '../api/client'

export function ErrorMessage({ error }: { error: unknown }) {
  if (!error) {
    return null
  }
  return (
    <p role="alert" className="mt-2 text-sm text-red-600">
      {getErrorMessage(error)}
    </p>
  )
}