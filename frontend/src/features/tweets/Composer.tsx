import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useId, useState, type FormEvent } from 'react'
import { ApiError } from '../../api/client'
import { Avatar } from '../../components/ui/Avatar'
import { Button } from '../../components/ui/Button'
import type { CurrentUser } from '../auth/api'
import { createTweet, TWEET_MAX_LENGTH, tweetLength } from './api'
import { profileKey, userTweetsKey } from '../users/cache'
import { prependToTimeline } from './cache'

// The counter turns amber this close to the limit, as a warning before it turns red
const WARNING_THRESHOLD = 20

export function Composer({ user }: { user: CurrentUser }) {
  const queryClient = useQueryClient()
  const [content, setContent] = useState('')
  const counterId = useId()
  const post = useMutation({
    mutationFn: createTweet,
    onSuccess: (tweet) => {
      prependToTimeline(queryClient, tweet)
      // The author's own tweets and tweet count changed too
      void queryClient.invalidateQueries({ queryKey: userTweetsKey(user.username) })
      void queryClient.invalidateQueries({ queryKey: profileKey(user.username) })
      setContent('')
    },
  })

  const length = tweetLength(content)
  const remaining = TWEET_MAX_LENGTH - length
  const canPost = length > 0 && remaining >= 0 && !post.isPending

  function onSubmit(event: FormEvent) {
    event.preventDefault()
    if (canPost) {
      post.mutate(content)
    }
  }

  return (
    <form onSubmit={onSubmit} className="flex gap-3 border-b border-slate-200 px-4 py-3">
      <Avatar username={user.username} displayName={user.displayName} />
      <div className="min-w-0 flex-1">
        <label htmlFor={`${counterId}-content`} className="sr-only">
          What is happening?
        </label>
        <textarea
          id={`${counterId}-content`}
          value={content}
          onChange={(event) => setContent(event.target.value)}
          placeholder="What is happening?"
          rows={3}
          aria-describedby={counterId}
          className="block w-full resize-none border-0 p-0 text-lg text-slate-900 outline-none placeholder:text-slate-400"
        />
        {post.isError && (
          <p role="alert" className="mt-2 text-sm text-red-600">
            {post.error instanceof ApiError ? post.error.message : 'Could not post. Try again.'}
          </p>
        )}
        <div className="mt-2 flex items-center justify-end gap-3 border-t border-slate-100 pt-2">
          <span
            id={counterId}
            aria-live="polite"
            className={`text-sm tabular-nums ${remaining < 0 ? 'font-semibold text-red-600' : remaining <= WARNING_THRESHOLD ? 'text-amber-600' : 'text-slate-500'}`}
          >
            {remaining} characters left
          </span>
          <Button type="submit" disabled={!canPost}>
            {post.isPending ? 'Posting…' : 'Post'}
          </Button>
        </div>
      </div>
    </form>
  )
}
