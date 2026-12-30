import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { listNotifications, markAllNotificationsRead, markNotificationRead } from '../api/notifications'
import { ErrorMessage } from '../components/ErrorMessage'
import { Pagination } from '../components/Pagination'
import { secondaryButtonClass } from '../components/styles'
import { formatDateTime } from '../lib/format'
import { describeNotification } from '../lib/notificationText'
import { useAction } from '../lib/useAction'
import { useUnreadCount } from '../lib/useUnreadCount'

const PAGE_SIZE = 20

export function NotificationsPage() {
  const [unreadOnly, setUnreadOnly] = useState(false)
  const [page, setPage] = useState(0)

  const notifications = useQuery({
    queryKey: ['notifications', 'list', unreadOnly, page],
    queryFn: () => listNotifications({ unreadOnly, page, size: PAGE_SIZE }),
    placeholderData: keepPreviousData,
  })
  const unread = useUnreadCount()
  // Everything under ['notifications'] is refreshed: the list, the badge, every page.
  const action = useAction([['notifications']])

  function toggleUnreadOnly(checked: boolean) {
    setUnreadOnly(checked)
    setPage(0)
  }

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-bold">Notifications</h1>
        <div className="flex items-center gap-4">
          <label className="flex items-center gap-2 text-sm text-slate-600">
            <input
              type="checkbox"
              checked={unreadOnly}
              onChange={(event) => toggleUnreadOnly(event.target.checked)}
            />
            Show unread only
          </label>
          <button
            type="button"
            disabled={action.isPending || (unread.data?.count ?? 0) === 0}
            onClick={() => action.mutate(() => markAllNotificationsRead())}
            className={secondaryButtonClass}
          >
            Mark all as read
          </button>
        </div>
      </div>
      <ErrorMessage error={action.error} />

      <div className="mt-6">
        {notifications.isPending && <p className="text-sm text-slate-500">Loading notifications…</p>}
        <ErrorMessage error={notifications.error} />

        {notifications.isSuccess && notifications.data.content.length === 0 && (
          <div className="rounded-lg border border-dashed border-slate-300 bg-white p-8 text-center">
            <p className="font-medium">{unreadOnly ? 'No unread notifications' : 'No notifications'}</p>
            <p className="mt-1 text-sm text-slate-600">
              You are notified when an issue is assigned to you, or when an issue you reported or work on is
              commented on or moved.
            </p>
            {page > 0 && (
              <button type="button" onClick={() => setPage(0)} className={`${secondaryButtonClass} mt-3`}>
                Back to the first page
              </button>
            )}
          </div>
        )}

        {notifications.isSuccess && notifications.data.content.length > 0 && (
          <>
            <ul
              className={`divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white shadow-sm ${
                notifications.isPlaceholderData ? 'opacity-60' : ''
              }`}
            >
              {notifications.data.content.map((item) => (
                <li key={item.id}>
                  <Link
                    to={`/w/${item.workspaceId}/projects/${item.projectId}/issues/${item.issueNumber}`}
                    onClick={() => {
                      if (!item.read) {
                        action.mutate(() => markNotificationRead(item.id))
                      }
                    }}
                    className={`flex items-start gap-3 px-4 py-3 hover:bg-slate-50 ${item.read ? '' : 'bg-indigo-50/60'}`}
                  >
                    <span
                      aria-hidden="true"
                      className={`mt-1.5 h-2 w-2 shrink-0 rounded-full ${item.read ? 'bg-transparent' : 'bg-indigo-600'}`}
                    />
                    <span className="min-w-0 flex-1">
                      <span className={`block text-sm ${item.read ? 'text-slate-700' : 'font-semibold text-slate-900'}`}>
                        {!item.read && <span className="sr-only">Unread: </span>}
                        {describeNotification(item)}
                      </span>
                      <span className="mt-0.5 block text-xs text-slate-500">
                        {item.workspaceName} · {formatDateTime(item.createdAt)}
                      </span>
                    </span>
                  </Link>
                </li>
              ))}
            </ul>
            <Pagination
              page={notifications.data.page}
              totalPages={notifications.data.totalPages}
              totalElements={notifications.data.totalElements}
              noun="notification"
              onPageChange={setPage}
            />
          </>
        )}
      </div>
    </div>
  )
}