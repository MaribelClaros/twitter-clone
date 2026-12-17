import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useCurrentUser } from '../auth/session'
import { timelineKey } from '../tweets/cache'
import { setFollowing, type Profile } from './api'
import { profileKey } from './cache'

/**
 * Follows or unfollows a user, showing the change on their profile right away. If the request fails the profile goes
 * back to how it was. Either way the counts are loaded again, since only the server knows them for sure.
 */
export function useToggleFollow() {
  const queryClient = useQueryClient()
  const { data: me } = useCurrentUser()
  return useMutation({
    mutationFn: (profile: Profile) => setFollowing(profile.username, !profile.followedByMe),
    onMutate: async (profile) => {
      const key = profileKey(profile.username)
      // A profile loading at this moment would overwrite the optimistic change with stale data
      await queryClient.cancelQueries({ queryKey: key })
      const follow = !profile.followedByMe
      queryClient.setQueryData<Profile>(key, (cached) =>
        cached === undefined
          ? cached
          : {
              ...cached,
              followedByMe: follow,
              followersCount: Math.max(0, cached.followersCount + (follow ? 1 : -1)),
            },
      )
    },
    onError: (_error, profile) => {
      queryClient.setQueryData<Profile>(profileKey(profile.username), (cached) =>
        cached === undefined
          ? cached
          : {
              ...cached,
              followedByMe: profile.followedByMe,
              followersCount: profile.followersCount,
            },
      )
    },
    onSettled: (_data, _error, profile) => {
      void queryClient.invalidateQueries({ queryKey: profileKey(profile.username) })
      if (me) {
        void queryClient.invalidateQueries({ queryKey: profileKey(me.username) })
      }
      // Their tweets now enter or leave the timeline
      void queryClient.invalidateQueries({ queryKey: timelineKey })
    },
  })
}
