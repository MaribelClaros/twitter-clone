import { useRef, useState } from 'react'
import { Link } from 'react-router'
import { Button } from '../../components/ui/Button'
import { Avatar } from '../../components/ui/Avatar'
import { HeartIcon, TrashIcon } from '../../components/ui/icons'
import { useCurrentUser } from '../auth/session'
import type { Tweet } from './api'
import { fullDate, shortAge } from './time'
import { useDeleteTweet } from './useDeleteTweet'
import { useToggleLike } from './useToggleLike'

export function TweetCard({ tweet }: { tweet: Tweet }) {
  const toggleLike = useToggleLike()
  const { author } = tweet
  const profilePath = `/u/${author.username}`
  const { data: me } = useCurrentUser()
  const isMine = me?.username.toLowerCase() === author.username.toLowerCase()

  return (
    <article
      className="flex gap-3 border-b border-slate-200 px-4 py-3"
      aria-label={`Tweet by ${author.displayName}`}
    >
      {/* The name below is the accessible link, so this one is skipped by keyboards and screen readers */}
      <Link to={profilePath} tabIndex={-1} aria-hidden="true" className="shrink-0">
        <Avatar username={author.username} displayName={author.displayName} />
      </Link>
      <div className="min-w-0 flex-1">
        <header className="flex items-baseline gap-1 text-sm">
          <Link to={profilePath} className="flex min-w-0 items-baseline gap-1 hover:underline">
            <span className="truncate font-bold text-slate-900">{author.displayName}</span>{' '}
            <span className="truncate text-slate-500">@{author.username}</span>
          </Link>
          <span className="text-slate-500" aria-hidden="true">
            ·
          </span>
          <time
            dateTime={tweet.createdAt}
            title={fullDate(tweet.createdAt)}
            className="shrink-0 text-slate-500"
          >
            {shortAge(tweet.createdAt)}
          </time>
        </header>
        {/* Keeps the author's line breaks and wraps long words or links instead of overflowing */}
        <p className="mt-1 whitespace-pre-wrap break-words text-slate-900">{tweet.content}</p>
        <div className="mt-2 flex items-center justify-between">
          <button
            type="button"
            onClick={() => toggleLike.mutate(tweet)}
            disabled={toggleLike.isPending}
            aria-pressed={tweet.likedByMe}
            aria-label={`Like, ${tweet.likeCount} ${tweet.likeCount === 1 ? 'like' : 'likes'}`}
            className={`-ml-2 flex items-center gap-1 rounded-full p-2 text-sm hover:bg-rose-50 hover:text-rose-600 ${tweet.likedByMe ? 'text-rose-600' : 'text-slate-500'}`}
          >
            <HeartIcon filled={tweet.likedByMe} />
            <span aria-hidden="true">{tweet.likeCount}</span>
          </button>
          {isMine && <DeleteTweet tweet={tweet} />}
        </div>
      </div>
    </article>
  )
}

/** Asks before deleting, since it cannot be undone, and keeps the keyboard focus where the user is working. */
function DeleteTweet({ tweet }: { tweet: Tweet }) {
  const deleteTweet = useDeleteTweet()
  const [confirming, setConfirming] = useState(false)
  const trigger = useRef<HTMLButtonElement>(null)

  function cancel() {
    setConfirming(false)
    deleteTweet.reset()
    // Back to the button that opened the question, so keyboard users do not lose their place
    requestAnimationFrame(() => trigger.current?.focus())
  }

  if (!confirming) {
    return (
      <button
        ref={trigger}
        type="button"
        onClick={() => setConfirming(true)}
        aria-label="Delete tweet"
        title="Delete tweet"
        className="rounded-full p-2 text-slate-500 hover:bg-red-50 hover:text-red-600"
      >
        <TrashIcon />
      </button>
    )
  }

  return (
    <div
      role="group"
      aria-label="Delete this tweet?"
      className="flex flex-wrap items-center gap-2 text-sm"
    >
      {deleteTweet.isError ? (
        <span role="alert" className="text-red-600">
          Could not delete. Try again.
        </span>
      ) : (
        <span className="text-slate-700">Delete this tweet? This cannot be undone.</span>
      )}
      <Button size="sm" variant="secondary" onClick={cancel} autoFocus>
        Cancel
      </Button>
      <Button
        size="sm"
        variant="danger"
        onClick={() => deleteTweet.mutate(tweet)}
        disabled={deleteTweet.isPending}
      >
        {deleteTweet.isPending ? 'Deleting…' : 'Delete'}
      </Button>
    </div>
  )
}
