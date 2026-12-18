import { useQuery } from '@tanstack/react-query'
import { useLocation, useNavigate, useParams } from 'react-router'
import { ApiError } from '../../api/client'
import { Button } from '../../components/ui/Button'
import { BackIcon } from '../../components/ui/icons'
import { Comments } from '../comments/Comments'
import { fetchTweet } from './api'
import { tweetKey } from './cache'
import { TweetCard } from './TweetCard'

/** A tweet on its own, with its comments. */
export function TweetPage() {
  // The route only matches with an id, so it is always there
  const tweetId = useParams().tweetId!
  const navigate = useNavigate()
  const location = useLocation()
  const tweet = useQuery({ queryKey: tweetKey(tweetId), queryFn: () => fetchTweet(tweetId) })

  function back() {
    // Back to where the user came from, or home when the page was opened directly, which has the default key
    if (location.key !== 'default') {
      void navigate(-1)
    } else {
      void navigate('/')
    }
  }

  return (
    <>
      <header className="sticky top-0 z-10 flex items-center gap-4 border-b border-line bg-surface/90 px-4 py-2 backdrop-blur">
        <button
          type="button"
          onClick={back}
          className="rounded-full p-2 text-fg-soft hover:bg-surface-strong"
          aria-label="Back"
        >
          <BackIcon />
        </button>
        <h1 className="text-xl font-bold text-fg">Tweet</h1>
      </header>
      {tweet.isPending ? (
        <p role="status" className="p-6 text-center text-fg-subtle">
          Loading tweet…
        </p>
      ) : tweet.isError ? (
        tweet.error instanceof ApiError && tweet.error.status === 404 ? (
          <p role="alert" className="p-6 text-center font-semibold text-fg">
            This tweet does not exist or was deleted
          </p>
        ) : (
          <div role="alert" className="p-6 text-center text-fg-muted">
            <p>Could not load this tweet.</p>
            <Button variant="secondary" className="mt-3" onClick={() => tweet.refetch()}>
              Try again
            </Button>
          </div>
        )
      ) : (
        <>
          <TweetCard
            tweet={tweet.data}
            isOwnPage
            onDeleted={() => void navigate('/', { replace: true })}
          />
          <Comments tweetId={tweetId} />
        </>
      )}
    </>
  )
}
