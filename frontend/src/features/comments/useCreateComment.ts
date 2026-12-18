import { useMutation, useQueryClient } from '@tanstack/react-query'
import { updateCachedTweet } from '../tweets/cache'
import { createComment } from './api'
import { appendComment } from './cache'

/** Posts a comment on the tweet, then shows it and counts it without loading the list again. */
export function useCreateComment(tweetId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (content: string) => createComment(tweetId, content),
    onSuccess: (comment) => {
      appendComment(queryClient, tweetId, comment)
      updateCachedTweet(queryClient, tweetId, (tweet) => ({
        ...tweet,
        commentCount: tweet.commentCount + 1,
      }))
    },
  })
}
