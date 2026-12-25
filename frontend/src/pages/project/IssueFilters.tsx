import type { FormEvent, ReactNode } from 'react'
import type { Label, Member } from '../../api/types'
import { inputClass, primaryButtonClass, secondaryButtonClass, selectClass } from '../../components/styles'
import {
  issuePriorities,
  issueStatuses,
  issueTypes,
  priorityLabel,
  statusLabel,
  typeLabel,
} from '../../lib/issueMeta'
import { sortOptions } from './issueQuery'


interface IssueFiltersProps {
  params: URLSearchParams
  members: Member[]
  labels: Label[]
  onChange: (changes: Record<string, string | undefined>) => void
}

const filterKeys = ['status', 'priority', 'type', 'assignee', 'label', 'q']

export function IssueFilters({ params, members, labels, onChange }: IssueFiltersProps) {
  const q = params.get('q') ?? ''
  const active = filterKeys.some((key) => params.get(key))
  const sortValue = sortOptions.find((option) => option.value === params.get('sort'))?.value ?? sortOptions[0].value

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const text = new FormData(event.currentTarget).get('q')
    const trimmed = typeof text === 'string' ? text.trim() : ''
    onChange({ q: trimmed || undefined })
  }

  function clearAll() {
    onChange(Object.fromEntries(filterKeys.map((key) => [key, undefined])))
  }

  return (
    <div className="mt-6 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      {/* key={q}: when the URL changes (back button, clear), the field resets to the new value */}
      <form key={q} onSubmit={handleSearch} className="flex gap-2">
        <input
          name="q"
          type="search"
          defaultValue={q}
          placeholder="Search titles and descriptions"
          aria-label="Search issues"
          className={inputClass}
        />
        <button type="submit" className={primaryButtonClass}>
          Search
        </button>
      </form>

      <div className="mt-3 flex flex-wrap items-end gap-3">
        <FilterSelect label="Status" value={params.get('status') ?? ''} onChange={(value) => onChange({ status: value || undefined })}>
          <option value="">Any</option>
          {issueStatuses.map((status) => (
            <option key={status} value={status}>
              {statusLabel[status]}
            </option>
          ))}
        </FilterSelect>

        <FilterSelect label="Priority" value={params.get('priority') ?? ''} onChange={(value) => onChange({ priority: value || undefined })}>
          <option value="">Any</option>
          {issuePriorities.map((priority) => (
            <option key={priority} value={priority}>
              {priorityLabel[priority]}
            </option>
          ))}
        </FilterSelect>

        <FilterSelect label="Type" value={params.get('type') ?? ''} onChange={(value) => onChange({ type: value || undefined })}>
          <option value="">Any</option>
          {issueTypes.map((type) => (
            <option key={type} value={type}>
              {typeLabel[type]}
            </option>
          ))}
        </FilterSelect>

        <FilterSelect label="Assignee" value={params.get('assignee') ?? ''} onChange={(value) => onChange({ assignee: value || undefined })}>
          <option value="">Anyone</option>
          <option value="unassigned">Unassigned</option>
          {members.map((member) => (
            <option key={member.userId} value={member.userId}>
              {member.fullName}
            </option>
          ))}
        </FilterSelect>

        <FilterSelect label="Label" value={params.get('label') ?? ''} onChange={(value) => onChange({ label: value || undefined })}>
          <option value="">Any</option>
          {labels.map((label) => (
            <option key={label.id} value={label.id}>
              {label.name}
            </option>
          ))}
        </FilterSelect>

        <FilterSelect label="Sort by" value={sortValue} onChange={(value) => onChange({ sort: value })}>
          {sortOptions.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </FilterSelect>

        {active && (
          <button type="button" onClick={clearAll} className={secondaryButtonClass}>
            Clear filters
          </button>
        )}
      </div>
    </div>
  )
}

interface FilterSelectProps {
  label: string
  value: string
  onChange: (value: string) => void
  children: ReactNode
}

export function FilterSelect({ label, value, onChange, children }: FilterSelectProps) {
  return (
    <label className="flex flex-col gap-1 text-xs font-medium text-slate-600">
      {label}
      <select value={value} onChange={(event) => onChange(event.target.value)} className={selectClass}>
        {children}
      </select>
    </label>
  )
}