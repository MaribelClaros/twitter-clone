import { useQuery } from '@tanstack/react-query'
import { fetchUnreadCount, unreadCountKey } from './api'

/** How many notifications the user has not seen. Live events refresh it as new ones arrive. */
export function useUnreadCount() {
  return useQuery({ queryKey: unreadCountKey, queryFn: fetchUnreadCount })
}
