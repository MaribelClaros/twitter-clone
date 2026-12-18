import { useRef, useState } from 'react'
import { Button } from './Button'
import { TrashIcon } from './icons'

type ConfirmDeleteProps = {
  /** What is deleted, such as "tweet", for the button and the question. */
  what: string
  isPending: boolean
  isError: boolean
  onDelete: () => void
  /** Called when the user changes their mind, to clear a failed attempt. */
  onCancel: () => void
}

/** Asks before deleting, since it cannot be undone, and keeps the keyboard focus where the user is working. */
export function ConfirmDelete({
  what,
  isPending,
  isError,
  onDelete,
  onCancel,
}: ConfirmDeleteProps) {
  const [confirming, setConfirming] = useState(false)
  const trigger = useRef<HTMLButtonElement>(null)

  function cancel() {
    setConfirming(false)
    onCancel()
    // Back to the button that opened the question, so keyboard users do not lose their place
    requestAnimationFrame(() => trigger.current?.focus())
  }

  if (!confirming) {
    return (
      <button
        ref={trigger}
        type="button"
        onClick={() => setConfirming(true)}
        aria-label={`Delete ${what}`}
        title={`Delete ${what}`}
        className="rounded-full p-2 text-fg-subtle hover:bg-danger-tint hover:text-danger"
      >
        <TrashIcon />
      </button>
    )
  }

  return (
    <div
      role="group"
      aria-label={`Delete this ${what}?`}
      className="flex flex-wrap items-center gap-2 text-sm"
    >
      {isError ? (
        <span role="alert" className="text-danger">
          Could not delete. Try again.
        </span>
      ) : (
        <span className="text-fg-soft">Delete this {what}? This cannot be undone.</span>
      )}
      <Button size="sm" variant="secondary" onClick={cancel} autoFocus>
        Cancel
      </Button>
      <Button size="sm" variant="danger" onClick={onDelete} disabled={isPending}>
        {isPending ? 'Deleting…' : 'Delete'}
      </Button>
    </div>
  )
}
