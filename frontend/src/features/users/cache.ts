import { tweetListsKey } from '../tweets/cache'

// Usernames are case-insensitive, so /u/Ana and /u/ana must share one cache entry

export const profileKey = (username: string) =>
  ['users', username.toLowerCase(), 'profile'] as const

/** Under the tweet lists prefix, so likes and other tweet updates reach a profile's tweets too. */
export const userTweetsKey = (username: string) =>
  [...tweetListsKey, 'user', username.toLowerCase()] as const
