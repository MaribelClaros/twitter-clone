import { useId, type ComponentProps } from 'react'

type TextAreaFieldProps = ComponentProps<'textarea'> & {
  label: string
  error?: string
  /** Shown under the field when there is no error, such as how many characters are left. */
  hint?: string
}

/** A labeled textarea that announces its error or hint to screen readers. */
export function TextAreaField({
  label,
  error,
  hint,
  className,
  ...textareaProps
}: TextAreaFieldProps) {
  const id = useId()
  const noteId = `${id}-note`
  const note = error ?? hint
  return (
    <div className={className}>
      <label htmlFor={id} className="mb-1 block text-sm font-medium text-slate-700">
        {label}
      </label>
      <textarea
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={note ? noteId : undefined}
        className="block w-full resize-none rounded-lg border border-slate-300 px-3 py-2 text-slate-900 outline-none focus:border-sky-500 focus:ring-2 focus:ring-sky-200 aria-invalid:border-red-500"
        {...textareaProps}
      />
      {note && (
        <p id={noteId} className={`mt-1 text-sm ${error ? 'text-red-600' : 'text-slate-500'}`}>
          {note}
        </p>
      )}
    </div>
  )
}
