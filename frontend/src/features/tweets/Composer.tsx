import { useMutation, useQueryClient } from '@tanstack/react-query'
import type { CurrentUser } from '../auth/api'
import { profileKey, userTweetsKey } from '../users/cache'
import { createTweet } from './api'
import { prependToTimeline } from './cache'
import { ComposeForm } from './ComposeForm'

export function Composer({ user }: { user: CurrentUser }) {
  const queryClient = useQueryClient()
  const post = useMutation({
    mutationFn: createTweet,
    onSuccess: (tweet) => {
      prependToTimeline(queryClient, tweet)
      // The author's own tweets and tweet count changed too
      void queryClient.invalidateQueries({ queryKey: userTweetsKey(user.username) })
      void queryClient.invalidateQueries({ queryKey: profileKey(user.username) })
    },
  })

  return (
    <ComposeForm
      author={user}
      label="What is happening?"
      submitLabel="Post"
      pendingLabel="Posting…"
      failureMessage="Could not post. Try again."
      rows={3}
      isPending={post.isPending}
      error={post.error}
      onSubmit={(content, clear) => post.mutate(content, { onSuccess: clear })}
    />
  )
}
