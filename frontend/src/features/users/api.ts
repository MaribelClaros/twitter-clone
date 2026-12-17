import { api } from '../../api/client'
import type { CursorPage } from '../../api/pagination'
import type { Tweet } from '../tweets/api'

/** A user's public profile. It never has the email, which only the account owner sees. */
export type Profile = {
  username: string
  displayName: string
  bio: string
  createdAt: string
  followersCount: number
  followingCount: number
  tweetsCount: number
  followedByMe: boolean
}

/** A user in a list, such as followers or search results. */
export type UserSummary = {
  username: string
  displayName: string
  bio: string
  followedByMe: boolean
}

/** Whom to follow or unfollow, and whether the viewer follows them now. Both a profile and a summary have it. */
export type FollowTarget = Pick<UserSummary, 'username' | 'followedByMe'>

export type FollowList = 'followers' | 'following'

export type ProfileChanges = { displayName: string; bio: string }

const userPath = (username: string) => `/users/${encodeURIComponent(username)}`

export function fetchProfile(username: string): Promise<Profile> {
  return api<Profile>(userPath(username))
}

export function updateProfile(username: string, changes: ProfileChanges): Promise<Profile> {
  return api<Profile>(userPath(username), { method: 'PATCH', body: changes })
}

export function fetchUserTweets(
  username: string,
  cursor: string | null,
): Promise<CursorPage<Tweet>> {
  const query = cursor ? `?cursor=${encodeURIComponent(cursor)}` : ''
  return api<CursorPage<Tweet>>(`${userPath(username)}/tweets${query}`)
}

export function fetchFollowList(
  username: string,
  list: FollowList,
  cursor: string | null,
): Promise<CursorPage<UserSummary>> {
  const query = cursor ? `?cursor=${encodeURIComponent(cursor)}` : ''
  return api<CursorPage<UserSummary>>(`${userPath(username)}/${list}${query}`)
}

/** Follows or unfollows. Both are idempotent. */
export function setFollowing(username: string, follow: boolean): Promise<void> {
  return api<void>(`${userPath(username)}/follow`, { method: follow ? 'PUT' : 'DELETE' })
}
