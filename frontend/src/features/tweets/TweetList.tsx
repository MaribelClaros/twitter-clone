import { useEffect, useRef } from 'react'
import type { CursorPage } from '../../api/pagination'
import { Button } from '../../components/ui/Button'
import type { Tweet } from './api'
import { TweetCard } from './TweetCard'

type TweetListProps = {
  pages: CursorPage<Tweet>[]
  hasNextPage: boolean
  isFetchingNextPage: boolean
  fetchNextPage: () => void
  emptyMessage: string
}

/**
 * Tweets of a paginated list. The next page loads when the end of the list scrolls into view, and a button does the
 * same for keyboards, screen readers and browsers without IntersectionObserver.
 */
export function TweetList({
  pages,
  hasNextPage,
  isFetchingNextPage,
  fetchNextPage,
  emptyMessage,
}: TweetListProps) {
  const sentinel = useRef<HTMLDivElement>(null)
  const tweets = pages.flatMap((page) => page.items)

  useEffect(() => {
    const element = sentinel.current
    if (!element || !hasNextPage || typeof IntersectionObserver === 'undefined') {
      return
    }
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((entry) => entry.isIntersecting) && !isFetchingNextPage) {
          fetchNextPage()
        }
      },
      // Starts loading a bit before the end is reached, so scrolling rarely stops
      { rootMargin: '400px' },
    )
    observer.observe(element)
    return () => observer.disconnect()
  }, [hasNextPage, isFetchingNextPage, fetchNextPage])

  if (tweets.length === 0) {
    return <p className="p-6 text-center text-slate-500">{emptyMessage}</p>
  }

  return (
    <>
      <ul aria-label="Tweets">
        {tweets.map((tweet) => (
          <li key={tweet.id}>
            <TweetCard tweet={tweet} />
          </li>
        ))}
      </ul>
      <div ref={sentinel} className="flex justify-center p-4">
        {hasNextPage ? (
          <Button variant="secondary" onClick={fetchNextPage} disabled={isFetchingNextPage}>
            {isFetchingNextPage ? 'Loading…' : 'Load more'}
          </Button>
        ) : (
          <p className="text-sm text-slate-400">You are all caught up</p>
        )}
      </div>
    </>
  )
}
