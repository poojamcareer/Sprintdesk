import type { FormEvent } from 'react'
import type { Label, Member } from '../../api/types'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '../../components/styles'
import { FilterSelect } from '../project/IssueFilters'

interface BoardFiltersProps {
  params: URLSearchParams
  members: Member[]
  labels: Label[]
  onChange: (changes: Record<string, string | undefined>) => void
}

const filterKeys = ['assignee', 'label', 'q']

export function BoardFilters({ params, members, labels, onChange }: BoardFiltersProps) {
  const q = params.get('q') ?? ''
  const active = filterKeys.some((key) => params.get(key))

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const text = new FormData(event.currentTarget).get('q')
    const trimmed = typeof text === 'string' ? text.trim() : ''
    onChange({ q: trimmed || undefined })
  }

  return (
    <div className="mt-4 flex flex-wrap items-end gap-3 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      {/* key={q}: when the URL changes (back button, clear), the field resets to the new value */}
      <form key={q} onSubmit={handleSearch} className="flex items-end gap-2">
        <label className="flex flex-col gap-1 text-xs font-medium text-slate-600">
          Search
          <input
            name="q"
            type="search"
            defaultValue={q}
            placeholder="Titles and descriptions"
            className={`${inputClass} w-56`}
          />
        </label>
        <button type="submit" className={primaryButtonClass}>
          Search
        </button>
      </form>

      <FilterSelect
        label="Assignee"
        value={params.get('assignee') ?? ''}
        onChange={(value) => onChange({ assignee: value || undefined })}
      >
        <option value="">Anyone</option>
        <option value="unassigned">Unassigned</option>
        {members.map((member) => (
          <option key={member.userId} value={member.userId}>
            {member.fullName}
          </option>
        ))}
      </FilterSelect>

      <FilterSelect
        label="Label"
        value={params.get('label') ?? ''}
        onChange={(value) => onChange({ label: value || undefined })}
      >
        <option value="">Any</option>
        {labels.map((label) => (
          <option key={label.id} value={label.id}>
            {label.name}
          </option>
        ))}
      </FilterSelect>

      {active && (
        <button
          type="button"
          onClick={() => onChange({ assignee: undefined, label: undefined, q: undefined })}
          className={secondaryButtonClass}
        >
          Clear filters
        </button>
      )}
    </div>
  )
}