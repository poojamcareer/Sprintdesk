import { initials } from '../lib/format'

export function Avatar({ name, size = 'sm' }: { name: string; size?: 'sm' | 'md' }) {
  const dimension = size === 'md' ? 'h-8 w-8 text-xs' : 'h-6 w-6 text-[10px]'
  return (
    <span
      title={name}
      aria-label={name}
      className={`inline-flex shrink-0 items-center justify-center rounded-full bg-indigo-100 font-semibold text-indigo-700 ${dimension}`}
    >
      {initials(name)}
    </span>
  )
}