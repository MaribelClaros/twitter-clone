import { api } from '../../api/client'
import type { CursorPage } from '../../api/pagination'

export type Notification = {
  id: string
  type: 'follow' | 'like' | 'comment'
  actor: { username: string; displayName: string }
  /** The liked or commented tweet. Null for follows. */
  tweet: { id: string; content: string } | null
  /** The new comment. Only for comments. */
  comment: { id: string; content: string } | null
  createdAt: string
  read: boolean
}

/** The backend stops counting here, so the badge shows "99+" from this number on. */
export const UNREAD_COUNT_CAP = 100

/** Everything about notifications is cached under this prefix, so one invalidation refreshes the list and the count. */
export const notificationsKey = ['notifications'] as const
export const notificationListKey = [...notificationsKey, 'list'] as const
export const unreadCountKey = [...notificationsKey, 'unread-count'] as const

export function fetchNotifications(cursor: string | null): Promise<CursorPage<Notification>> {
  return api<CursorPage<Notification>>(
    `/notifications${cursor ? `?cursor=${encodeURIComponent(cursor)}` : ''}`,
  )
}

export async function fetchUnreadCount(): Promise<number> {
  const { count } = await api<{ count: number }>('/notifications/unread-count')
  return count
}

/** Marks the given notification and every older one as read, leaving any that arrived later unread. */
export function markRead(upToId: string): Promise<void> {
  return api<void>('/notifications/read', { method: 'POST', body: { upToId } })
}
