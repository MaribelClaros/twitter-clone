import type { InfiniteData, QueryClient } from '@tanstack/react-query'
import type { CursorPage } from '../../api/pagination'
import type { Tweet } from './api'

/** Every list of tweets is cached under this prefix, so one update reaches the timeline and profiles alike. */
export const tweetListsKey = ['tweets'] as const

export const timelineKey = [...tweetListsKey, 'timeline'] as const

/** A single tweet, for its own page. Kept apart from the lists, whose cached data has another shape. */
export function tweetKey(tweetId: string) {
  return ['tweet', tweetId] as const
}

export type TweetPages = InfiniteData<CursorPage<Tweet>, string | null>

/** Applies a change to a tweet in every cached list that shows it and on its own page. */
export function updateCachedTweet(
  queryClient: QueryClient,
  tweetId: string,
  update: (tweet: Tweet) => Tweet,
) {
  queryClient.setQueryData<Tweet>(tweetKey(tweetId), (tweet) =>
    tweet === undefined ? tweet : update(tweet),
  )
  queryClient.setQueriesData<TweetPages>({ queryKey: tweetListsKey }, (data) =>
    data === undefined
      ? data
      : {
          ...data,
          pages: data.pages.map((page) => ({
            ...page,
            items: page.items.map((tweet) => (tweet.id === tweetId ? update(tweet) : tweet)),
          })),
        },
  )
}

/**
 * Takes a tweet out of every cached list. The cursors stay valid: each page keeps the cursor the server gave it, which
 * points past its last row whether or not that row is still there.
 */
export function removeTweetFromLists(queryClient: QueryClient, tweetId: string) {
  queryClient.setQueriesData<TweetPages>({ queryKey: tweetListsKey }, (data) =>
    data === undefined
      ? data
      : {
          ...data,
          pages: data.pages.map((page) => ({
            ...page,
            items: page.items.filter((tweet) => tweet.id !== tweetId),
          })),
        },
  )
}

/** Puts a new tweet at the top of the timeline without loading it again. */
export function prependToTimeline(queryClient: QueryClient, tweet: Tweet) {
  queryClient.setQueryData<TweetPages>(timelineKey, (data) => {
    const [first, ...rest] = data?.pages ?? []
    if (data === undefined || first === undefined) {
      return data
    }
    return { ...data, pages: [{ ...first, items: [tweet, ...first.items] }, ...rest] }
  })
}
