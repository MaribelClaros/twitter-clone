import { api } from '../../api/client'
import type { CursorPage } from '../../api/pagination'

export const TWEET_MAX_LENGTH = 280

export type Tweet = {
  id: string
  content: string
  createdAt: string
  author: { username: string; displayName: string }
  likeCount: number
  likedByMe: boolean
  commentCount: number
}

export type LikeStatus = Pick<Tweet, 'likeCount' | 'likedByMe'>

export function fetchTimeline(cursor: string | null): Promise<CursorPage<Tweet>> {
  return api<CursorPage<Tweet>>(`/timeline${cursor ? `?cursor=${encodeURIComponent(cursor)}` : ''}`)
}

export function fetchTweet(tweetId: string): Promise<Tweet> {
  return api<Tweet>(`/tweets/${encodeURIComponent(tweetId)}`)
}

export function createTweet(content: string): Promise<Tweet> {
  return api<Tweet>('/tweets', { method: 'POST', body: { content } })
}

export function deleteTweet(tweetId: string): Promise<void> {
  return api<void>(`/tweets/${encodeURIComponent(tweetId)}`, { method: 'DELETE' })
}

/** Likes or unlikes. Both are idempotent, and the answer has the real count to correct an optimistic one. */
export function setLiked(tweetId: string, liked: boolean): Promise<LikeStatus> {
  return api<LikeStatus>(`/tweets/${encodeURIComponent(tweetId)}/like`, {
    method: liked ? 'PUT' : 'DELETE',
  })
}

/** Length as the backend counts it: Unicode code points, so an emoji is one character. */
export function tweetLength(content: string): number {
  return [...content.trim()].length
}
