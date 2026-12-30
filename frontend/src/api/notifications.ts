import { api } from './client'
import type { AppNotification, Page } from './types'

export interface NotificationQuery {
  unreadOnly: boolean
  page: number
  size: number
}

export function listNotifications(query: NotificationQuery) {
  return api<Page<AppNotification>>('/api/notifications', {
    params: { unreadOnly: query.unreadOnly, page: query.page, size: query.size },
  })
}

export function getUnreadCount() {
  return api<{ count: number }>('/api/notifications/unread-count')
}

export function markNotificationRead(id: string) {
  return api<void>(`/api/notifications/${id}/read`, { method: 'POST' })
}

export function markAllNotificationsRead() {
  return api<void>('/api/notifications/read-all', { method: 'POST' })
}