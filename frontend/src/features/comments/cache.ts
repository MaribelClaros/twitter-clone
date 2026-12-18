import type { InfiniteData, QueryClient } from '@tanstack/react-query'
import type { CursorPage } from '../../api/pagination'
import type { Comment } from './api'

export type CommentPages = InfiniteData<CursorPage<Comment>, string | null>

export function commentsKey(tweetId: string) {
  return ['comments', tweetId] as const
}

/**
 * Shows a new comment at the end of the list, where it belongs oldest first. Only when every page is loaded: with
 * more pages to load it comes with the last of them, so it never shows twice or out of order.
 */
export function appendComment(queryClient: QueryClient, tweetId: string, comment: Comment) {
  queryClient.setQueryData<CommentPages>(commentsKey(tweetId), (data) => {
    const last = data?.pages.at(-1)
    if (data === undefined || last === undefined || last.nextCursor !== null) {
      return data
    }
    return {
      ...data,
      pages: [...data.pages.slice(0, -1), { ...last, items: [...last.items, comment] }],
    }
  })
}

/** Takes a comment out of the list. Each page keeps its cursor, which stays valid without the row. */
export function removeComment(queryClient: QueryClient, tweetId: string, commentId: string) {
  queryClient.setQueryData<CommentPages>(commentsKey(tweetId), (data) =>
    data === undefined
      ? data
      : {
          ...data,
          pages: data.pages.map((page) => ({
            ...page,
            items: page.items.filter((comment) => comment.id !== commentId),
          })),
        },
  )
}
