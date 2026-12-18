import { useInfiniteQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef } from 'react'
import { Link } from 'react-router'
import { Avatar } from '../../components/ui/Avatar'
import { Button } from '../../components/ui/Button'
import { CommentIcon, HeartIcon, UserIcon } from '../../components/ui/icons'
import { LoadMore } from '../../components/ui/LoadMore'
import { fullDate, shortAge } from '../tweets/time'
import {
  fetchNotifications,
  markRead,
  notificationListKey,
  unreadCountKey,
  type Notification,
} from './api'

export function NotificationsPage() {
  const notifications = useInfiniteQuery({
    queryKey: notificationListKey,
    queryFn: ({ pageParam }) => fetchNotifications(pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (lastPage) => lastPage.nextCursor,
  })
  useMarkShownAsRead(notifications.data?.pages[0]?.items[0])

  return (
    <>
      <header className="sticky top-0 z-10 border-b border-line bg-surface/90 px-4 py-3 backdrop-blur">
        <h1 className="text-xl font-bold text-fg">Notifications</h1>
      </header>
      {notifications.isPending ? (
        <p role="status" className="p-6 text-center text-fg-subtle">
          Loading notifications…
        </p>
      ) : notifications.isError ? (
        <div role="alert" className="p-6 text-center text-fg-muted">
          <p>Could not load your notifications.</p>
          <Button variant="secondary" className="mt-3" onClick={() => notifications.refetch()}>
            Try again
          </Button>
        </div>
      ) : (
        <NotificationList
          notifications={notifications.data.pages.flatMap((page) => page.items)}
          hasNextPage={notifications.hasNextPage}
          isFetchingNextPage={notifications.isFetchingNextPage}
          fetchNextPage={() => notifications.fetchNextPage()}
        />
      )}
    </>
  )
}

/**
 * Marks as read everything up to the newest notification shown, once per newest one. The list keeps its unread
 * highlight until it reloads, so the user still sees what is new on this visit.
 */
function useMarkShownAsRead(newest: Notification | undefined) {
  const queryClient = useQueryClient()
  const { mutate } = useMutation({
    mutationFn: markRead,
    onSettled: () => queryClient.invalidateQueries({ queryKey: unreadCountKey }),
  })
  const marked = useRef<string | null>(null)

  useEffect(() => {
    if (newest && !newest.read && marked.current !== newest.id) {
      marked.current = newest.id
      mutate(newest.id)
    }
  }, [newest, mutate])
}

type NotificationListProps = {
  notifications: Notification[]
  hasNextPage: boolean
  isFetchingNextPage: boolean
  fetchNextPage: () => void
}

function NotificationList({ notifications, ...loadMore }: NotificationListProps) {
  if (notifications.length === 0) {
    return (
      <p className="p-6 text-center text-fg-subtle">
        No notifications yet. You will see here when someone follows you, or likes or comments on
        your tweets.
      </p>
    )
  }

  return (
    <>
      <ul aria-label="Notifications">
        {notifications.map((notification) => (
          <li key={notification.id}>
            <NotificationRow notification={notification} />
          </li>
        ))}
      </ul>
      <LoadMore {...loadMore} />
    </>
  )
}

const ICONS = {
  follow: { icon: <UserIcon />, color: 'text-accent' },
  like: { icon: <HeartIcon filled />, color: 'text-like' },
  comment: { icon: <CommentIcon />, color: 'text-accent' },
}

const ACTIONS = { like: 'liked', comment: 'commented on' }

function NotificationRow({ notification }: { notification: Notification }) {
  const { actor, tweet, comment } = notification
  const profilePath = `/u/${actor.username}`
  const { icon, color } = ICONS[notification.type]

  return (
    <article
      className={`flex gap-3 border-b border-line px-4 py-3 ${notification.read ? '' : 'bg-accent-tint'}`}
    >
      <span className={`mt-2 shrink-0 ${color}`}>{icon}</span>
      <div className="min-w-0 flex-1">
        {/* The name below is the accessible link, so this one is skipped by keyboards and screen readers */}
        <Link to={profilePath} tabIndex={-1} aria-hidden="true">
          <Avatar username={actor.username} displayName={actor.displayName} />
        </Link>
        <p className="mt-1 text-fg">
          {!notification.read && <span className="sr-only">New: </span>}
          <Link to={profilePath} className="font-bold hover:underline">
            {actor.displayName}
          </Link>{' '}
          {notification.type === 'follow' ? (
            'followed you'
          ) : (
            <>
              {ACTIONS[notification.type]}{' '}
              {tweet ? (
                <Link to={`/tweets/${tweet.id}`} className="font-semibold hover:underline">
                  your tweet
                </Link>
              ) : (
                'your tweet'
              )}
            </>
          )}
          <span className="text-fg-subtle" aria-hidden="true">
            {' · '}
          </span>
          <time
            dateTime={notification.createdAt}
            title={fullDate(notification.createdAt)}
            className="text-fg-subtle"
          >
            {shortAge(notification.createdAt)}
          </time>
        </p>
        {comment && (
          <p className="mt-1 whitespace-pre-wrap break-words text-fg">{comment.content}</p>
        )}
        {tweet && (
          <p className="mt-1 whitespace-pre-wrap break-words text-fg-subtle">{tweet.content}</p>
        )}
      </div>
    </article>
  )
}
