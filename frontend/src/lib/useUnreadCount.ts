import { useQuery } from '@tanstack/react-query'
import { getUnreadCount } from '../api/notifications'

export function useUnreadCount() {
  return useQuery({ queryKey: ['notifications', 'unread-count'], queryFn: getUnreadCount })
}