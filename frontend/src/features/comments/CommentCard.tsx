import { Link } from 'react-router'
import { Avatar } from '../../components/ui/Avatar'
import { ConfirmDelete } from '../../components/ui/ConfirmDelete'
import { useCurrentUser } from '../auth/session'
import { fullDate, shortAge } from '../tweets/time'
import type { Comment } from './api'
import { useDeleteComment } from './useDeleteComment'

export function CommentCard({ comment, tweetId }: { comment: Comment; tweetId: string }) {
  const deleteComment = useDeleteComment(tweetId)
  const { author } = comment
  const profilePath = `/u/${author.username}`
  const { data: me } = useCurrentUser()
  const isMine = me?.username.toLowerCase() === author.username.toLowerCase()

  return (
    <article
      className="flex gap-3 border-b border-line px-4 py-3"
      aria-label={`Comment by ${author.displayName}`}
    >
      {/* The name below is the accessible link, so this one is skipped by keyboards and screen readers */}
      <Link to={profilePath} tabIndex={-1} aria-hidden="true" className="shrink-0">
        <Avatar username={author.username} displayName={author.displayName} />
      </Link>
      <div className="min-w-0 flex-1">
        <header className="flex items-start justify-between gap-2">
          <p className="flex min-w-0 items-baseline gap-1 text-sm">
            <Link to={profilePath} className="flex min-w-0 items-baseline gap-1 hover:underline">
              <span className="truncate font-bold text-fg">{author.displayName}</span>{' '}
              <span className="truncate text-fg-subtle">@{author.username}</span>
            </Link>
            <span className="text-fg-subtle" aria-hidden="true">
              ·
            </span>
            <time
              dateTime={comment.createdAt}
              title={fullDate(comment.createdAt)}
              className="shrink-0 text-fg-subtle"
            >
              {shortAge(comment.createdAt)}
            </time>
          </p>
          {isMine && (
            <ConfirmDelete
              what="comment"
              isPending={deleteComment.isPending}
              isError={deleteComment.isError}
              onDelete={() => deleteComment.mutate(comment)}
              onCancel={() => deleteComment.reset()}
            />
          )}
        </header>
        <p className="mt-1 whitespace-pre-wrap break-words text-fg">{comment.content}</p>
      </div>
    </article>
  )
}
