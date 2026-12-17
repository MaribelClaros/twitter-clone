import type { FieldValues, Path, UseFormSetError } from 'react-hook-form'
import { ApiError } from '../../api/client'

/**
 * Shows a failed request on the form. Field errors from the backend go under their field, as "Email is already
 * registered.", and anything else becomes the form-level message this returns.
 */
export function showServerErrors<Form extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<Form>,
  labels: Record<Path<Form>, string>,
): string | undefined {
  if (!(error instanceof ApiError)) {
    return 'Could not reach the server. Try again.'
  }
  const unknownFields = error.fieldErrors.filter((fieldError) => {
    const label = labels[fieldError.field as Path<Form>]
    if (label === undefined) {
      return true
    }
    setError(fieldError.field as Path<Form>, { message: `${label} ${fieldError.message}.` })
    return false
  })
  if (error.fieldErrors.length > 0 && unknownFields.length === 0) {
    return undefined
  }
  return error.message
}
