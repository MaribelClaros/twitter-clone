import { useMutation, useQueryClient } from '@tanstack/react-query'
import { ApiError } from '../../api/client'
import { profileKey } from '../users/cache'
import { deleteTweet, type Tweet } from './api'
import { removeTweetFromLists } from './cache'

/**
 * Deletes one of the viewer's tweets. It is not optimistic: deleting cannot be undone, so the tweet leaves the
 * screen only once the server confirms. A 404 means it was already gone, from another tab for example, so it is
 * removed as well.
 */
export function useDeleteTweet() {
  const queryClient = useQueryClient()
  const remove = (tweet: Tweet) => {
    removeTweetFromLists(queryClient, tweet.id)
    // The author's tweet count changed
    void queryClient.invalidateQueries({ queryKey: profileKey(tweet.author.username) })
  }
  return useMutation({
    mutationFn: (tweet: Tweet) => deleteTweet(tweet.id),
    onSuccess: (_data, tweet) => remove(tweet),
    onError: (error, tweet) => {
      if (error instanceof ApiError && error.status === 404) {
        remove(tweet)
      }
    },
  })
}
