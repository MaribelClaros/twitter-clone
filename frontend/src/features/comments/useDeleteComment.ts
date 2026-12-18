import { useMutation, useQueryClient } from '@tanstack/react-query'
import { ApiError } from '../../api/client'
import { updateCachedTweet } from '../tweets/cache'
import { deleteComment, type Comment } from './api'
import { removeComment } from './cache'

/**
 * Deletes one of the viewer's comments once the server confirms, as tweets are. A 404 means it was already gone, so
 * it is removed as well.
 */
export function useDeleteComment(tweetId: string) {
  const queryClient = useQueryClient()
  const remove = (comment: Comment) => {
    removeComment(queryClient, tweetId, comment.id)
    updateCachedTweet(queryClient, tweetId, (tweet) => ({
      ...tweet,
      commentCount: Math.max(0, tweet.commentCount - 1),
    }))
  }
  return useMutation({
    mutationFn: (comment: Comment) => deleteComment(comment.id),
    onSuccess: (_data, comment) => remove(comment),
    onError: (error, comment) => {
      if (error instanceof ApiError && error.status === 404) {
        remove(comment)
      }
    },
  })
}
