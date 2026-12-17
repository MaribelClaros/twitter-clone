import { Link } from 'react-router'
import { Avatar } from '../../components/ui/Avatar'
import { LoadMore, type LoadMoreProps } from '../../components/ui/LoadMore'
import { useCurrentUser } from '../auth/session'
import type { UserSummary } from './api'
import { FollowButton } from './FollowButton'

type UserListProps = {
  users: UserSummary[]
  label: string
  emptyMessage: string
  /** For a paginated list. Without it the list is complete, as search results are. */
  loadMore?: LoadMoreProps
}

/** Users, each with a follow button. */
export function UserList({ users, label, emptyMessage, loadMore }: UserListProps) {
  if (users.length === 0) {
    return <p className="p-6 text-center text-slate-500">{emptyMessage}</p>
  }

  return (
    <>
      <ul aria-label={label}>
        {users.map((user) => (
          <li key={user.username.toLowerCase()}>
            <UserRow user={user} />
          </li>
        ))}
      </ul>
      {loadMore && <LoadMore {...loadMore} />}
    </>
  )
}

function UserRow({ user }: { user: UserSummary }) {
  const { data: me } = useCurrentUser()
  const isMe = me?.username.toLowerCase() === user.username.toLowerCase()
  const profilePath = `/u/${user.username}`

  return (
    <div className="flex gap-3 border-b border-slate-200 px-4 py-3">
      {/* The name below is the accessible link, so this one is skipped by keyboards and screen readers */}
      <Link to={profilePath} tabIndex={-1} aria-hidden="true" className="shrink-0">
        <Avatar username={user.username} displayName={user.displayName} />
      </Link>
      <div className="min-w-0 flex-1">
        <div className="flex items-start justify-between gap-3">
          <Link to={profilePath} className="min-w-0 hover:underline">
            <span className="block truncate font-bold text-slate-900">{user.displayName}</span>{' '}
            <span className="block truncate text-sm text-slate-500">@{user.username}</span>
          </Link>
          {!isMe && <FollowButton target={user} size="sm" />}
        </div>
        {user.bio && (
          <p className="mt-1 line-clamp-2 break-words text-sm text-slate-700">{user.bio}</p>
        )}
      </div>
    </div>
  )
}
