import { useInfiniteQuery } from '@tanstack/react-query'
import { Button } from '../../components/ui/Button'
import { useCurrentUser } from '../auth/session'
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
