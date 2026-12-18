import type { CursorPage } from '../../api/pagination'
import { LoadMore } from '../../components/ui/LoadMore'
import type { Tweet } from './api'
import { TweetCard } from './TweetCard'

type TweetListProps = {
  pages: CursorPage<Tweet>[]
  hasNextPage: boolean
  isFetchingNextPage: boolean
  fetchNextPage: () => void
  emptyMessage: string
}

/** Tweets of a paginated list, loading more as the user scrolls. */
export function TweetList({ pages, emptyMessage, ...loadMore }: TweetListProps) {
  const tweets = pages.flatMap((page) => page.items)

  if (tweets.length === 0) {
    return <p className="p-6 text-center text-fg-subtle">{emptyMessage}</p>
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
      <LoadMore {...loadMore} />
    </>
  )
}
