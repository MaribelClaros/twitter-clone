import { Link } from 'react-router'
import { Avatar } from '../../components/ui/Avatar'
import { ConfirmDelete } from '../../components/ui/ConfirmDelete'
import { CommentIcon, HeartIcon } from '../../components/ui/icons'
import { useCurrentUser } from '../auth/session'
import type { Tweet } from './api'
import { fullDate, shortAge } from './time'
import { useDeleteTweet } from './useDeleteTweet'
import { useToggleLike } from './useToggleLike'

type TweetCardProps = {
  tweet: Tweet
  /** Set on the tweet's own page, where links to that same page would lead nowhere. */
  isOwnPage?: boolean
  /** Called once the tweet is deleted, for the tweet's page to leave it. */
  onDeleted?: () => void
}

export function TweetCard({ tweet, isOwnPage = false, onDeleted }: TweetCardProps) {
  const toggleLike = useToggleLike()
  const deleteTweet = useDeleteTweet(onDeleted)
  const { author } = tweet
  const profilePath = `/u/${author.username}`
  const tweetPath = `/tweets/${tweet.id}`
  const { data: me } = useCurrentUser()
  const isMine = me?.username.toLowerCase() === author.username.toLowerCase()
  const comments = `${tweet.commentCount} ${tweet.commentCount === 1 ? 'comment' : 'comments'}`

  const time = (
    <time dateTime={tweet.createdAt} title={fullDate(tweet.createdAt)}>
      {shortAge(tweet.createdAt)}
    </time>
  )

  return (
    <article
      className="flex gap-3 border-b border-line px-4 py-3"
      aria-label={`Tweet by ${author.displayName}`}
    >
      {/* The name below is the accessible link, so this one is skipped by keyboards and screen readers */}
      <Link to={profilePath} tabIndex={-1} aria-hidden="true" className="shrink-0">
        <Avatar username={author.username} displayName={author.displayName} />
      </Link>
      <div className="min-w-0 flex-1">
        <header className="flex items-baseline gap-1 text-sm">
          <Link to={profilePath} className="flex min-w-0 items-baseline gap-1 hover:underline">
            <span className="truncate font-bold text-fg">{author.displayName}</span>{' '}
            <span className="truncate text-fg-subtle">@{author.username}</span>
          </Link>
          <span className="text-fg-subtle" aria-hidden="true">
            ·
          </span>
          {/* As on most social apps, the time is the link to the tweet itself */}
          {isOwnPage ? (
            <span className="shrink-0 text-fg-subtle">{time}</span>
          ) : (
            <Link to={tweetPath} className="shrink-0 text-fg-subtle hover:underline">
              {time}
            </Link>
          )}
        </header>
        {/* Keeps the author's line breaks and wraps long words or links instead of overflowing */}
        <p className="mt-1 whitespace-pre-wrap break-words text-fg">{tweet.content}</p>
        <div className="mt-2 flex items-center justify-between">
          <div className="-ml-2 flex items-center gap-6">
            {isOwnPage ? (
              <span className="flex items-center gap-1 p-2 text-sm text-fg-subtle">
                <CommentIcon />
                <span aria-hidden="true">{tweet.commentCount}</span>
                <span className="sr-only">{comments}</span>
              </span>
            ) : (
              <Link
                to={tweetPath}
                aria-label={`Comment, ${comments}`}
                title="Comment"
                className="flex items-center gap-1 rounded-full p-2 text-sm text-fg-subtle hover:bg-accent-tint hover:text-accent-strong"
              >
                <CommentIcon />
                <span aria-hidden="true">{tweet.commentCount}</span>
              </Link>
            )}
            <button
              type="button"
              onClick={() => toggleLike.mutate(tweet)}
              disabled={toggleLike.isPending}
              aria-pressed={tweet.likedByMe}
              aria-label={`Like, ${tweet.likeCount} ${tweet.likeCount === 1 ? 'like' : 'likes'}`}
              className={`flex items-center gap-1 rounded-full p-2 text-sm hover:bg-like-tint hover:text-like ${tweet.likedByMe ? 'text-like' : 'text-fg-subtle'}`}
            >
              <HeartIcon filled={tweet.likedByMe} />
              <span aria-hidden="true">{tweet.likeCount}</span>
            </button>
          </div>
          {isMine && (
            <ConfirmDelete
              what="tweet"
              isPending={deleteTweet.isPending}
              isError={deleteTweet.isError}
              onDelete={() => deleteTweet.mutate(tweet)}
              onCancel={() => deleteTweet.reset()}
            />
          )}
        </div>
      </div>
    </article>
  )
}
