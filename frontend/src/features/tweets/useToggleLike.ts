import { useMutation, useQueryClient } from '@tanstack/react-query'
import { setLiked, type Tweet } from './api'
import { tweetListsKey, updateTweetInLists } from './cache'

/**
 * Likes or unlikes a tweet, showing the change right away. If the request fails the tweet goes back to how it was,
 * and when it succeeds the server's count replaces the guessed one.
 */
export function useToggleLike() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (tweet: Tweet) => setLiked(tweet.id, !tweet.likedByMe),
    onMutate: async (tweet) => {
      // A list loading at this moment would overwrite the optimistic change with stale data
      await queryClient.cancelQueries({ queryKey: tweetListsKey })
      const liked = !tweet.likedByMe
      updateTweetInLists(queryClient, tweet.id, (cached) => ({
        ...cached,
        likedByMe: liked,
        likeCount: Math.max(0, cached.likeCount + (liked ? 1 : -1)),
      }))
    },
    onError: (_error, tweet) => {
      updateTweetInLists(queryClient, tweet.id, (cached) => ({
        ...cached,
        likedByMe: tweet.likedByMe,
        likeCount: tweet.likeCount,
      }))
    },
    onSuccess: (status, tweet) => {
      updateTweetInLists(queryClient, tweet.id, (cached) => ({ ...cached, ...status }))
    },
  })
}
