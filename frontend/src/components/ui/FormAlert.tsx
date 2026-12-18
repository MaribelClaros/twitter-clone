/** An error about the whole form, announced as soon as it appears. */
export function FormAlert({ message }: { message: string }) {
  return (
    <p role="alert" className="rounded-lg bg-danger-tint px-3 py-2 text-sm text-danger-strong">
      {message}
    </p>
  )
}
