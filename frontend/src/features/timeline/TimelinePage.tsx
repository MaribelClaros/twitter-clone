import { useInfiniteQuery } from '@tanstack/react-query'
import { Button } from '../../components/ui/Button'
import { useCurrentUser } from '../auth/session'
import { useLiveEvents } from '../realtime/liveEvents'
import { fetchTimeline } from '../tweets/api'
import { timelineKey } from '../tweets/cache'
import { Composer } from '../tweets/Composer'
import { TweetList } from '../tweets/TweetList'

export function TimelinePage() {
  const { data: user } = useCurrentUser()
  const timeline = useInfiniteQuery({
    queryKey: timelineKey,
    queryFn: ({ pageParam }) => fetchTimeline(pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (lastPage) => lastPage.nextCursor,
  })

  return (
    <>
      <header className="sticky top-0 z-10 border-b border-slate-200 bg-white/90 px-4 py-3 backdrop-blur">
        <h1 className="text-xl font-bold text-slate-900">Home</h1>
      </header>
      {user && <Composer user={user} />}
      <NewTweetsBanner onShow={() => timeline.refetch()} />
      {timeline.isPending ? (
        <p role="status" className="p-6 text-center text-slate-500">
          Loading tweets…
        </p>
      ) : timeline.isError ? (
        <div role="alert" className="p-6 text-center text-slate-600">
          <p>Could not load your timeline.</p>
          <Button variant="secondary" className="mt-3" onClick={() => timeline.refetch()}>
            Try again
          </Button>
        </div>
      ) : (
        <TweetList
          pages={timeline.data.pages}
          hasNextPage={timeline.hasNextPage}
          isFetchingNextPage={timeline.isFetchingNextPage}
          fetchNextPage={() => timeline.fetchNextPage()}
          emptyMessage="Your timeline is empty. Post something or follow people to see their tweets here."
        />
      )}
    </>
  )
}

/**
 * Says how many tweets arrived since the timeline loaded, and shows them only when asked, so the list never moves
 * while the user reads it.
 */
function NewTweetsBanner({ onShow }: { onShow: () => void }) {
  const { newTweets, clearNewTweets } = useLiveEvents()
  if (newTweets === 0) {
    return null
  }

  function show() {
    clearNewTweets()
    onShow()
    window.scrollTo({ top: 0 })
  }

  return (
    <button
      type="button"
      onClick={show}
      className="w-full border-b border-slate-200 py-3 text-center text-sky-600 hover:bg-slate-50"
    >
      Show {newTweets} new {newTweets === 1 ? 'tweet' : 'tweets'}
    </button>
  )
}
