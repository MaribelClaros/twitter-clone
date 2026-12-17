import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useCurrentUser } from '../auth/session'
import { timelineKey } from '../tweets/cache'
import { setFollowing, type FollowTarget, type Profile } from './api'
import { followListKey, profileKey, setFollowedInLists } from './cache'

/**
 * Follows or unfollows a user, showing the change right away on their profile and in every list that shows them. If
 * the request fails everything goes back to how it was. Either way the counts are loaded again, since only the server
 * knows them for sure.
 */
export function useToggleFollow() {
  const queryClient = useQueryClient()
  const { data: me } = useCurrentUser()
  return useMutation({
    mutationFn: (target: FollowTarget) => setFollowing(target.username, !target.followedByMe),
    onMutate: async (target) => {
      const key = profileKey(target.username)
      // A profile loading at this moment would overwrite the optimistic change with stale data
      await queryClient.cancelQueries({ queryKey: key })
      const previousProfile = queryClient.getQueryData<Profile>(key)
      const follow = !target.followedByMe
      if (previousProfile !== undefined) {
        queryClient.setQueryData<Profile>(key, {
          ...previousProfile,
          followedByMe: follow,
          followersCount: Math.max(0, previousProfile.followersCount + (follow ? 1 : -1)),
        })
      }
      setFollowedInLists(queryClient, target.username, follow)
      return { previousProfile }
    },
    onError: (_error, target, context) => {
      if (context?.previousProfile !== undefined) {
        queryClient.setQueryData(profileKey(target.username), context.previousProfile)
      }
      setFollowedInLists(queryClient, target.username, target.followedByMe)
    },
    onSettled: (_data, _error, target) => {
      void queryClient.invalidateQueries({ queryKey: profileKey(target.username) })
      // Their tweets now enter or leave the timeline
      void queryClient.invalidateQueries({ queryKey: timelineKey })
      // These lists gain or lose a row. They are only marked stale, so a list on screen does not drop the row
      // under the pointer, and the change shows the next time it opens
      void queryClient.invalidateQueries({
        queryKey: followListKey(target.username, 'followers'),
        refetchType: 'none',
      })
      if (me) {
        void queryClient.invalidateQueries({ queryKey: profileKey(me.username) })
        void queryClient.invalidateQueries({
          queryKey: followListKey(me.username, 'following'),
          refetchType: 'none',
        })
      }
    },
  })
}
