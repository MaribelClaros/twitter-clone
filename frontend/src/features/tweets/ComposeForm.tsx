import { useId, useState, type FormEvent } from 'react'
import { ApiError } from '../../api/client'
import { Avatar } from '../../components/ui/Avatar'
import { Button } from '../../components/ui/Button'
import { TWEET_MAX_LENGTH, tweetLength } from './api'

// The counter turns amber this close to the limit, as a warning before it turns red
const WARNING_THRESHOLD = 20

type ComposeFormProps = {
  author: { username: string; displayName: string }
  /** Names the text box for screen readers and is its placeholder. */
  label: string
  submitLabel: string
  pendingLabel: string
  failureMessage: string
  rows: number
  isPending: boolean
  error: Error | null
  /** Called with the text to post. The form clears only when {@code clear} is called, once posting worked. */
  onSubmit: (content: string, clear: () => void) => void
}

/** Text box with the 280 character limit that tweets and comments share, counted the way the backend counts. */
export function ComposeForm({
  author,
  label,
  submitLabel,
  pendingLabel,
  failureMessage,
  rows,
  isPending,
  error,
  onSubmit,
}: ComposeFormProps) {
  const [content, setContent] = useState('')
  const counterId = useId()

  const length = tweetLength(content)
  const remaining = TWEET_MAX_LENGTH - length
  const canPost = length > 0 && remaining >= 0 && !isPending

  function submit(event: FormEvent) {
    event.preventDefault()
    if (canPost) {
      onSubmit(content, () => setContent(''))
    }
  }

  return (
    <form onSubmit={submit} className="flex gap-3 border-b border-line px-4 py-3">
      <Avatar username={author.username} displayName={author.displayName} />
      <div className="min-w-0 flex-1">
        <label htmlFor={`${counterId}-content`} className="sr-only">
          {label}
        </label>
        <textarea
          id={`${counterId}-content`}
          value={content}
          onChange={(event) => setContent(event.target.value)}
          placeholder={label}
          rows={rows}
          aria-describedby={counterId}
          className="block w-full resize-none border-0 p-0 text-lg text-fg outline-none placeholder:text-fg-subtle"
        />
        {error && (
          <p role="alert" className="mt-2 text-sm text-danger">
            {error instanceof ApiError ? error.message : failureMessage}
          </p>
        )}
        <div className="mt-2 flex items-center justify-end gap-3 border-t border-line-subtle pt-2">
          <span
            id={counterId}
            aria-live="polite"
            className={`text-sm tabular-nums ${remaining < 0 ? 'font-semibold text-danger' : remaining <= WARNING_THRESHOLD ? 'text-warning' : 'text-fg-subtle'}`}
          >
            {remaining} characters left
          </span>
          <Button type="submit" disabled={!canPost}>
            {isPending ? pendingLabel : submitLabel}
          </Button>
        </div>
      </div>
    </form>
  )
}
