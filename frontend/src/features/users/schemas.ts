import { z } from 'zod'

// The same rules the backend applies to a user's public fields. Lengths count code points, as the backend does.

export const DISPLAY_NAME_MAX_LENGTH = 50
export const BIO_MAX_LENGTH = 160

export const codePoints = (text: string) => [...text].length

export const displayNameSchema = z
  .string()
  .trim()
  .min(1, 'Enter a display name.')
  .refine(
    (name) => codePoints(name) <= DISPLAY_NAME_MAX_LENGTH,
    `Display name must be at most ${DISPLAY_NAME_MAX_LENGTH} characters.`,
  )

export const profileSchema = z.object({
  displayName: displayNameSchema,
  bio: z
    .string()
    .trim()
    .refine(
      (bio) => codePoints(bio) <= BIO_MAX_LENGTH,
      `Bio must be at most ${BIO_MAX_LENGTH} characters.`,
    ),
})

export type ProfileForm = z.infer<typeof profileSchema>
