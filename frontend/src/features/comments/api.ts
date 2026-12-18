import { api } from '../../api/client'
import type { CursorPage } from '../../api/pagination'

export type Comment = {
  id: string
  content: string
  createdAt: string
  author: { username: string; displayName: string }
}

/** A tweet's comments, oldest first. */
export function fetchComments(
  tweetId: string,
  cursor: string | null,
): Promise<CursorPage<Comment>> {
  const query = cursor ? `?cursor=${encodeURIComponent(cursor)}` : ''
  return api<CursorPage<Comment>>(`/tweets/${encodeURIComponent(tweetId)}/comments${query}`)
}

export function createComment(tweetId: string, content: string): Promise<Comment> {
  return api<Comment>(`/tweets/${encodeURIComponent(tweetId)}/comments`, {
    method: 'POST',
    body: { content },
  })
}

export function deleteComment(commentId: string): Promise<void> {
  return api<void>(`/comments/${encodeURIComponent(commentId)}`, { method: 'DELETE' })
}
