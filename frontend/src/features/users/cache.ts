import type { InfiniteData, QueryClient } from '@tanstack/react-query'
import type { CursorPage } from '../../api/pagination'
import { tweetListsKey } from '../tweets/cache'
import type { FollowList, UserSummary } from './api'

// Usernames are case-insensitive, so /u/Ana and /u/ana must share one cache entry

export const profileKey = (username: string) =>
  ['users', username.toLowerCase(), 'profile'] as const

/** Under the tweet lists prefix, so likes and other tweet updates reach a profile's tweets too. */
export const userTweetsKey = (username: string) =>
  [...tweetListsKey, 'user', username.toLowerCase()] as const

/** Every list of users is cached under this prefix, so a follow reaches all the lists that show that user. */
export const userListsKey = ['userLists'] as const

/** Search results, by the query as the backend sees it: trimmed and ignoring case. */
export const searchKey = (query: string) =>
  [...userListsKey, 'search', query.toLowerCase()] as const

export const followListKey = (username: string, list: FollowList) =>
  [...userListsKey, list, username.toLowerCase()] as const

type UserItems = { items: UserSummary[] }

// Follow lists are paginated and search results are a single list, so both shapes are cached under the prefix
type CachedUsers = InfiniteData<CursorPage<UserSummary>, string | null> | UserItems

/** Sets whether the viewer follows a user, in every cached list that shows them. */
export function setFollowedInLists(
  queryClient: QueryClient,
  username: string,
  followedByMe: boolean,
) {
  const target = username.toLowerCase()
  const update = <T extends UserItems>(list: T): T => ({
    ...list,
    items: list.items.map((user) =>
      user.username.toLowerCase() === target ? { ...user, followedByMe } : user,
    ),
  })
  queryClient.setQueriesData<CachedUsers>({ queryKey: userListsKey }, (data) => {
    if (data === undefined) {
      return data
    }
    return 'pages' in data ? { ...data, pages: data.pages.map(update) } : update(data)
  })
}
