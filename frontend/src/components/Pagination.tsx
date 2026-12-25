import { secondaryButtonClass } from './styles'

interface PaginationProps {
  /** Zero-based page index, as the API uses. */
  page: number
  totalPages: number
  totalElements: number
  noun: string
  onPageChange: (page: number) => void
}

export function Pagination({ page, totalPages, totalElements, noun, onPageChange }: PaginationProps) {
  return (
    <div className="mt-4 flex items-center justify-between text-sm text-slate-600">
      <span>
        {totalElements} {noun}
        {totalElements === 1 ? '' : 's'}
      </span>
      {totalPages > 1 && (
        <div className="flex items-center gap-3">
          <button
            type="button"
            disabled={page <= 0}
            onClick={() => onPageChange(page - 1)}
            className={secondaryButtonClass}
          >
            Previous
          </button>
          <span>
            Page {page + 1} of {totalPages}
          </span>
          <button
            type="button"
            disabled={page + 1 >= totalPages}
            onClick={() => onPageChange(page + 1)}
            className={secondaryButtonClass}
          >
            Next
          </button>
        </div>
      )}
    </div>
  )
}